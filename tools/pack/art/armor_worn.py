#!/usr/bin/env python3
"""Authoring script for the worn-armor equipment textures (batch armor-worn).

    python3 tools/pack/art/armor_worn.py              # writes sprites + resourcepack/equipment/armor.yml
    python3 tools/pack/art/armor_worn.py --check      # validates the drawings only (no writes)
    python3 tools/pack/build.py --strict && python3 tools/pack/preview_armor.py --all   # review sheets

Scope (docs/modules/item.md §8.4): equipment assets resona:<band>_<heavy|light|robe> (24) and
resona:set_<bellwarden_oath|windrunner|prism_sage|ashen_choir> (4). Each asset has two 64x32 layers in the
vanilla humanoid layout (26.4 HumanoidModel.createArmorMeshSet, confirmed from the client jar):

    humanoid           helmet  = head box (+1.0) AND its hat child (+1.5)  -> two shells: paint an outer
                                 cap / brim / crest in the hat region over the inner coif / hood
                       chest   = body + both arms (+1.0)
                       boots   = both legs (+1.0)                          -> lower rows of the leg region
    humanoid_leggings  leggings = body ("waist", +0.5) + both legs (+0.5)

The left arm / left leg reuse the right limb's region mirrored, so arm and leg drawings are symmetric in
light (top-lit, no left/right bias) and any one-sided detail (a sash end, a strap) appears on both limbs.

A drawing is given per face, in UV-net order, as rows of whitespace-separated tokens::

    head_top   8x8                       arm_top    4x4
    head       right | front | left | back      (8 wide each, 8 rows; "left" may be omitted = mirror of right)
    hat_top / hat                        same, outer shell (optional)
    body_top   8x4                       body       right | front | left | back  (4, 8, 4, 8 wide; 12 rows)
    arm        outer | front | inner | back    (4 wide each; 12 rows)
    boots      outer | front | inner | back    (4 wide each; 12 rows, usually only the lower rows painted)
    boots_bottom 4x4
    waist      right | front | left | back     (leggings layer body, 12 rows; usually lower rows only)
    legs       outer | front | inner | back    (leggings layer, 12 rows), legs_top 4x4

'.' is transparent. Letters are palette keys from the asset's key map (shared role letters per weight class,
see the band modules). Upper-case pattern letters expand to a 2-tone 1 px checker by absolute texel position
(mail rings): the asset's ``patterns`` maps a letter to (key_even, key_odd), or to a function
(x, y) -> key for other regular fabrics (wound wraps, bark grain; see ``wraps`` / ``grain``).

The written sprite YAML (resourcepack/sprites/equipment/<id>.yml, <id>_legs.yml) is the shipped source.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

SPRITES = ROOT / "resourcepack" / "sprites" / "equipment"
DECL = ROOT / "resourcepack" / "equipment" / "armor.yml"

BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
WEIGHTS = ["heavy", "light", "robe"]
SETS = ["bellwarden_oath", "windrunner", "prism_sage", "ashen_choir", "mire_boatman", "tightrope_troupe"]

COMMON = {"o": "ink.1", "k": "ink.0", "i": "ink.2"}

# region origins and face layout -------------------------------------------------------------
# part: (origin u, v, w, h, d)
PARTS = {
    "head": (0, 0, 8, 8, 8),
    "hat": (32, 0, 8, 8, 8),
    "body": (16, 16, 8, 12, 4),
    "arm": (40, 16, 4, 12, 4),
    "leg": (0, 16, 4, 12, 4),
}


def face_rects(part):
    u, v, w, h, d = PARTS[part]
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }


def _rows(text):
    rows = [r for r in text.strip("\n").split("\n")]
    return [r.strip() for r in rows if r.strip() != ""]


def parse_block(text, widths, where):
    """Rows of whitespace-separated tokens -> list of faces (each a list of row strings)."""
    rows = _rows(text)
    faces = [[] for _ in widths]
    for n, r in enumerate(rows):
        toks = r.split()
        if len(toks) != len(widths):
            raise ValueError(f"{where}: row {n}: expected {len(widths)} tokens, got {len(toks)}: {r!r}")
        for i, (t, w) in enumerate(zip(toks, widths)):
            if len(t) != w:
                raise ValueError(f"{where}: row {n} token {i}: width {len(t)} != {w}: {t!r}")
            faces[i].append(t)
    return faces


def wraps(lit, base, shade):
    """Wound cloth / bandage turns: 4 px turns sloping 1 down per 2 across ((x // 2 + y) % 4), each lit on its
    upper edge, two texels of body, and a shaded lower edge where it tucks under the next turn. A 45-degree
    1 px line breaks into gravel on 4 px wide limb faces; this shallower slope reads as wrapping in game."""
    seq = (lit, base, base, shade)

    def f(x, y):
        return seq[(x // 2 + y) % 4]
    return f


def grain(base, line, length=3, cols=(2, 6), alt=(0, 4)):
    """Vertical bark / wood grain: streaks `length` rows long on columns `cols`, the next band of rows
    offset to `alt` (brick rhythm, never random)."""
    def f(x, y):
        band = (y // length) % 2
        c = cols if band == 0 else alt
        return line if (x % 8) in c else base
    return f


def mirror(face):
    return [r[::-1] for r in face]


class Worn:
    """One equipment asset: two 64x32 char grids composed from per-face drawings."""

    def __init__(self, ident, keys, note, patterns=None):
        self.id = ident
        self.keys = dict(COMMON)
        self.keys.update(keys)
        self.note = note.strip()
        self.patterns = patterns or {}
        self.grid = {"humanoid": [["."] * 64 for _ in range(32)],
                     "humanoid_leggings": [["."] * 64 for _ in range(32)]}
        self.has_wings = False

    # -- placement
    def _put(self, layer, part, face, rows, where):
        u, v, w, h = face_rects(part)[face]
        if len(rows) != h or any(len(r) != w for r in rows):
            raise ValueError(f"{self.id} {where}: {part}.{face} must be {w}x{h}, got "
                             f"{len(rows[0]) if rows else 0}x{len(rows)}")
        g = self.grid[layer]
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                g[v + y][u + x] = ch

    def _sides(self, layer, part, text, where, mirror_left=True):
        u, v, w, h, d = PARTS[part]
        rows = _rows(text)
        ntok = len(rows[0].split()) if rows else 0
        if ntok == 3 and mirror_left:
            right, front, back = parse_block(text, (d, w, w), where)
            left = mirror(right)
        else:
            right, front, left, back = parse_block(text, (d, w, d, w), where)
        if len(right) != h:
            raise ValueError(f"{self.id} {where}: {part} needs {h} rows, got {len(right)}")
        for f, rows_ in (("right", right), ("front", front), ("left", left), ("back", back)):
            self._put(layer, part, f, rows_, where)

    def _square(self, layer, part, face, text, where):
        u, v, w, h = face_rects(part)[face]
        (rows,) = parse_block(text, (w,), where)
        self._put(layer, part, face, rows, where)

    def head(self, sides, top, hat=None, hat_top=None):
        self._sides("humanoid", "head", sides, "head")
        self._square("humanoid", "head", "top", top, "head_top")
        if hat:
            self._sides("humanoid", "hat", hat, "hat")
        if hat_top:
            self._square("humanoid", "hat", "top", hat_top, "hat_top")
        return self

    def body(self, sides, top=None, bottom=None):
        self._sides("humanoid", "body", sides, "body")
        if top:
            self._square("humanoid", "body", "top", top, "body_top")
        if bottom:
            self._square("humanoid", "body", "bottom", bottom, "body_bottom")
        return self

    def arm(self, sides, top=None, bottom=None):
        self._sides("humanoid", "arm", sides, "arm", mirror_left=False)
        if top:
            self._square("humanoid", "arm", "top", top, "arm_top")
        if bottom:
            self._square("humanoid", "arm", "bottom", bottom, "arm_bottom")
        return self

    def boots(self, sides, bottom=None):
        self._sides("humanoid", "leg", sides, "boots", mirror_left=False)
        if bottom:
            self._square("humanoid", "leg", "bottom", bottom, "boots_bottom")
        return self

    def waist(self, sides, top=None):
        self._sides("humanoid_leggings", "body", sides, "waist")
        if top:
            self._square("humanoid_leggings", "body", "top", top, "waist_top")
        return self

    def legs(self, sides, top=None):
        self._sides("humanoid_leggings", "leg", sides, "legs", mirror_left=False)
        if top:
            self._square("humanoid_leggings", "leg", "top", top, "legs_top")
        return self

    def wings(self, back, front=None):
        """Cloak on the elytra model (equipment layer 'wings', 64x32; WingsLayer draws it for any chest asset
        that has the layer). Box texOffs(22, 0), 10 x 20 x 2: back face (36, 2) is the outside of the cloak,
        column 0 = the shoulder (outer) edge, rows from the neck down; the right wing mirrors it. Only the
        outer half of each wing shows from behind (the other wing covers the inner half). The front face
        (24, 2) is optional (the layer renders without culling, so an unpainted front shows the back face)."""
        self.grid.setdefault("wings", [["."] * 64 for _ in range(32)])
        self.has_wings = True
        (rows,) = parse_block(back, (10,), "wings")
        if len(rows) != 20:
            raise ValueError(f"{self.id} wings: back face needs 20 rows, got {len(rows)}")
        g = self.grid["wings"]
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                g[2 + y][36 + x] = ch
        if front:
            (rows,) = parse_block(front, (10,), "wings front")
            for y, r in enumerate(rows):
                for x, ch in enumerate(r):
                    g[2 + y][24 + x] = ch
        return self

    def paint(self, part, face, art, x0=0, y0=0, layer="humanoid"):
        """Overlay a decal on one face after the template is drawn: rows of key letters, '_' keeps the texel
        below, '.' clears it. Arms / legs carry it on both limbs (mirrored UVs); body 'right' does not touch
        'left' (paint both for a symmetric detail)."""
        u, v, w, h = face_rects(part)[face]
        g = self.grid[layer]
        for y, r in enumerate(_rows(art)):
            for x, ch in enumerate(r):
                if ch == "_":
                    continue
                X, Y = x0 + x, y0 + y
                if not (0 <= X < w and 0 <= Y < h):
                    raise ValueError(f"{self.id}: decal outside {part}.{face} at {X},{Y}")
                g[v + Y][u + X] = ch
        return self

    def recolor(self, part, face, cells, layer="humanoid"):
        """Set listed texels of one face: cells = {(x, y): key}."""
        u, v, w, h = face_rects(part)[face]
        for (x, y), ch in cells.items():
            self.grid[layer][v + y][u + x] = ch
        return self

    # -- output
    def pixels(self, layer):
        out = []
        for y, row in enumerate(self.grid[layer]):
            line = []
            for x, ch in enumerate(row):
                if ch in self.patterns:
                    pat = self.patterns[ch]
                    if callable(pat):
                        ch = pat(x, y)
                    else:
                        a, b = pat
                        ch = a if (x + y) % 2 == 0 else b
                line.append(ch)
            out.append("".join(line))
        return out

    def check(self):
        for layer in self.grid:
            px = self.pixels(layer)
            used = {c for r in px for c in r if c != "."}
            missing = used - set(self.keys)
            if missing:
                raise ValueError(f"{self.id} {layer}: undefined keys {sorted(missing)}")
        if all(c == "." for r in self.pixels("humanoid") for c in r):
            raise ValueError(f"{self.id}: humanoid layer empty")
        if all(c == "." for r in self.pixels("humanoid_leggings") for c in r):
            raise ValueError(f"{self.id}: humanoid_leggings layer empty")

    def yaml(self, layer):
        px = self.pixels(layer)
        used = {c for r in px for c in r if c != "."}
        what = {"humanoid": "helmet (head + hat shell), chestplate (body + arms), boots (legs)",
                "humanoid_leggings": "leggings (waist + legs)",
                "wings": "cloak on the elytra model (chestplate)"}[layer]
        lines = [f"# resona:{self.id} - {layer} layer: {what}."]
        lines += [f"# {l}" for l in self.note.splitlines()]
        lines.append("# Generated by tools/pack/art/armor_worn.py (hand-drawn faces); edit there and re-run.")
        lines.append("keys:")
        for k in sorted(used, key=lambda s: (not s.isalpha(), s.lower(), s)):
            lines.append(f'  "{k}": {self.keys[k]}')
        lines.append("pixels: |")
        lines += ["  " + r for r in px]
        return "\n".join(lines) + "\n"


def expected_ids():
    return [f"{b}_{w}" for w in WEIGHTS for b in BANDS] + [f"set_{s}" for s in SETS]


def hero_assets():
    """Hero sets (armor_hero_worn.py): they replace the band drawing of the same id; class variants
    (<asset>__<class>) are extra assets the plugin picks for wearers of that class."""
    import armor_hero_worn
    import armor_band_worn      # the other bands and the sets in the same language (docs/ART.md 밴드 전개)
    return armor_hero_worn.assets(Worn) + armor_band_worn.assets(Worn)


def all_assets():
    import importlib
    assets = []
    for name in ("armor_worn_heavy", "armor_worn_light", "armor_worn_robe", "armor_worn_sets"):
        try:
            mod = importlib.import_module(name)
        except ModuleNotFoundError as e:
            if e.name == name:
                continue
            raise
        assets += mod.assets(Worn)
    hero = hero_assets()
    ids = {h.id for h in hero}
    return [a for a in assets if a.id not in ids] + hero


def write(assets):
    SPRITES.mkdir(parents=True, exist_ok=True)
    for a in assets:
        (SPRITES / f"{a.id}.yml").write_text(a.yaml("humanoid"), encoding="utf-8")
        (SPRITES / f"{a.id}_legs.yml").write_text(a.yaml("humanoid_leggings"), encoding="utf-8")
        if a.has_wings:
            (SPRITES / f"{a.id}_wings.yml").write_text(a.yaml("wings"), encoding="utf-8")
    lines = [
        "# Worn armor (equipment assets resona:<id>, docs/modules/item.md §8.4): 8 bands x heavy/light/robe + 4 sets.",
        "# Sprites: resourcepack/sprites/equipment/<id>.yml (humanoid: helmet + chest + boots) and <id>_legs.yml",
        "# (humanoid_leggings), authored with tools/pack/art/armor_worn.py. Review: tools/pack/preview_armor.py.",
        "equipment:",
    ]
    for a in sorted(assets, key=lambda a: a.id):
        lines.append(f"  {a.id}:")
        lines.append(f"    humanoid: {{sprite: equipment/{a.id}}}")
        lines.append(f"    humanoid_leggings: {{sprite: equipment/{a.id}_legs}}")
        if a.has_wings:
            lines.append(f"    wings: {{sprite: equipment/{a.id}_wings}}")
    DECL.parent.mkdir(parents=True, exist_ok=True)
    DECL.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args(argv)
    assets = all_assets()
    ids = [x.id for x in assets]
    dup = {i for i in ids if ids.count(i) > 1}
    assert not dup, f"duplicate assets {dup}"
    for x in assets:
        x.check()
    missing = [i for i in expected_ids() if i not in ids]
    if not a.check:
        write(assets)
        print(f"wrote {len(assets)} equipment assets ({2 * len(assets)} sprites) -> "
              f"{SPRITES.relative_to(ROOT)}, {DECL.relative_to(ROOT)}")
    if missing:
        print(f"missing {len(missing)}: {missing}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
