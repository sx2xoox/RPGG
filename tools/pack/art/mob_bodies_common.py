#!/usr/bin/env python3
"""Shared helpers for the original mob bodies (docs/modules/mob_bodies.md §6.2). Batch generators
(tools/pack/art/mob_bodies_<n>.py) import this module; they never edit it (requests go through the main session).

Three kinds of art:

``Body``   3D item model (rig part, 3D head or new hand model). Same model grammar as the pets and mounts
           (cosmetic_models.py): feet on y = 0, facing -Z, x centred on 8, 16 units = 1 block, coordinates in -16..32,
           one atlas per body shared by its frames. Every face carries ``tintindex 0`` and the item definition a
           ``custom_model_data`` colour tint (default white), so the rig turns a hidden-base body red when it is hurt
           (BodyRigs.HURT_TINT) like the vanilla hurt overlay.
           Heads (``kind="head"``) use the NPC hat convention (npc_hats.py): display.head scale 1.6, one unit = one skin
           texel, the head spans 4..12 on every axis, the face is north.
``Shell``  64x32 equipment layers in the vanilla armor UV layout (armor_worn.py): ``humanoid`` (chest = body + arms,
           boots = legs, helmet unused - heads are 3D), ``humanoid_leggings`` (waist + legs), ``wings`` (cloak) and
           ``wolf_body`` (the wolf model, 26.4 WolfModel at +0.2). Unlike player armor, a mob shell paints the arm and
           leg ends (gloves, soles): the vanilla body must not show through anywhere.
writers    sprites (resourcepack/sprites/equipment/mob_<id>*.yml), models (resourcepack/models/mob_body/),
           atlases (resourcepack/textures/item/mob_body/), item and equipment declarations.
previews   contact sheets: Body frames from four sides, Shell on a humanoid (with its 3D head) or on a wolf.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from PIL import Image, ImageDraw  # noqa: E402

import cosmetic_models as cm  # noqa: E402
from cosmetic_models import (FACES, SIDES, bands, euler_xyz, eyes_on, flat, legs, over, pts,  # noqa: E402,F401
                             ramp, shade, QUAD)
from rpack.palette import Palette  # noqa: E402

RP = ROOT / "resourcepack"
# raw sculpts; tools/pack/art/mob_finish.py turns them into the shipped models and textures
MODELS = RP / "mob_src" / "models"
TEXTURES = RP / "mob_src" / "textures"
SPRITES = RP / "sprites" / "equipment"
PREVIEWS = RP / "build" / "previews" / "mob_bodies"
VANILLA = Path("/home/user/mcclient/assets/assets/minecraft/textures/entity")
TINT = [{"type": "minecraft:custom_model_data", "index": 0, "default": 16777215}]


def palette():
    return Palette(RP / "palette.yml")


# ============================================================================================ 3D bodies
MASS: dict[str, tuple] = {}  # body id -> (sx, sz), registered by remake generators before building


class Body(cm.Creature):
    """A 3D mob body model with frames. ``kind``: "rig" (display part), "head" (head slot) or "hand"."""

    def __init__(self, ident, pal, note, kind="rig", tex=64):
        super().__init__(ident, kind, pal, note, tex)
        if ident in MASS:
            self.mass = MASS[ident]

    mass = None  # (sx, sz): widen/deepen the whole body about x = 8, z = 8 (mob_remake.md §7 humanoid mass pass)

    def box(self, frm, to, paint, faces=FACES, rot=None, name="", glow=0, key=None):
        if self.mass:
            sx, sz = self.mass
            S = lambda p: (min(32, max(-16, 8 + (p[0] - 8) * sx)), p[1], min(32, max(-16, 8 + (p[2] - 8) * sz)))  # noqa: E731
            frm, to = S(frm), S(to)
            if rot:
                rot = (rot[0], rot[1], S(rot[2]))
        el = super().box(frm, to, paint, faces, rot, name, glow, key)
        for f in el["faces"].values():
            f["tintindex"] = 0
        return el

    def model_id(self, frame):
        first = next(iter(self.frames))
        return f"mob_body/{self.id}" if frame == first else f"mob_body/{self.id}_{frame}"

    def model(self, frame):
        tex = f"resona:item/mob_body/{self.id}"
        doc = {
            "credit": "RESONA - authored with tools/pack/art/mob_bodies_*.py",
            "texture_size": [self.atlas.size, self.atlas.size],
            "textures": {"0": tex, "particle": tex},
            "elements": self.frames[frame],
        }
        if self.kind == "head":
            doc["display"] = {
                "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.6, 1.6, 1.6]},
                "gui": {"rotation": [30, 45, 0], "translation": [0, -2, 0], "scale": [0.8, 0.8, 0.8]},
            }
        else:
            doc["display"] = self.display(next(iter(self.frames)))
        return doc


# bodies sculpted anew in mob_round.py / mob_boss.py: the older generators still declare them, but no longer write their files
ROUND = {"echo_rat", "echo_rat_white", "rust_ooze_body", "rust_ooze_verdigris_body", "sand_burrower", "dune_whale_rm",
         "clockwork_beetle_body", "remake/ember_ooze", "remake/ember_ooze_swollen", "remake/null_ooze",
         "remake/null_ooze_clear", "remake/plague_toad", "remake/plague_toad_pale", "remake/toad_mother",
         "remake/rare_toad_king", "remake/bog_leech", "remake/hollow_boar", "remake/hollow_boar_pale",
         *(f"prop_{n}" for n in ("crate", "cart_wheel", "cog", "cog_egg", "mirror", "ice_pillar", "cradle", "ember_child", "pit_prop", "boulder", "lamp", "candle", "wax", "hush", "old_serban", "rampart", "masonry", "log", "stump", "glass_spine", "shade_lance", "shade_right", "shade_left", "fare", "tally_heap", "tally_stone", "bell_shard", "king_hand_l", "king_hand_r", "curtain", "hood_low", "hood_mid", "hood_high", "hood_idle", "flood", "root_spike", "coffin_lid", "grave_6", "grave_5", "grave_4", "grave_3", "grave_2", "grave_1", "tape", "great_hook", "lever", "chain_line", "runner_stone", "mill_wheel", "bale", "furrow", "soil", "lynx_shadow", "scrap_board", "scrap_shield", "scrap_nails", "steeple", "puddle", "lure_bell", "spent_arrow", "snare", "drawn_line", "slate_fire", "slate_ice", "slate_bolt", "ring_stake", "open_fan")),
         *(f"bandit_king_bran_{n}_rm" for n in ("body", "axe", "hook", "pack")),
         *(f"cog_queen_clocara_{n}_rm" for n in ("body", "legr", "legl", "wheel",)),
         *(f"mirror_queen_isera_{n}_rm" for n in ("body", "armr", "arml", "skirt", "halo",)),
         *(f"silent_king_orvin_{n}_rm" for n in ("horse", "rider", "lance", "shield", "flag",)),
         *(f"bog_matron_hessa_{n}_rm" for n in ("stump", "body", "house", "arms", "thin", "yoke",)),
         *(f"amur_{n}_rm" for n in ("digger", "spitter", "hider")),
         *(f"devourer_amur_{n}_rm" for n in ("jaws", "trunk", "forer", "forel", "rear", "mine",)),
         *(f"plowbadger_{n}_rm" for n in ("trunk", "head", "fore", "hind")), *(f"emptyshadow_{n}_rm" for n in ("trunk", "head", "fore", "hind")),
         *(f"nailback_{n}_rm" for n in ("trunk", "head", "legs", "board", "shield", "nailr", "naill", "bare_body", "bare_head", "bare_legs", "ball")),
         *(f"soundowl_{n}_rm" for n in ("trunk", "head", "legs", "wingr", "wingl")), *(f"coldember_{n}_rm" for n in ("trunk", "head", "legs")),
         *(f"spareleg_{n}_rm" for n in ("head", "seg_body", "bare_body", "torn_body", "tail_body")),
         *(f"undercloud_{n}_rm" for n in ("trunk", "roof", "spire", "wingr", "wingl", "tail")),
         *(f"trophy_{n}" for n in ("plowbadger", "nailback", "emptyshadow", "soundowl", "coldember", "spareleg", "undercloud", "gudrun", "rinomaren", "isolde", "ottma", "camillo", "ransha")),
         *(f"{m}_{n}_rm" for m, x in (("gudrun", ("sword",)), ("rinomaren", ("arms",)), ("isolde", ("staff", "slates")), ("ottma", ("held",)),
                                      ("camillo", ("chain",)), ("ransha", ("fans",))) for n in ("body", "head", "limbs", *x)),
         *(f"archbishop_serban_{n}_rm" for n in ("robe", "head", "armsu", "armsl")),
         "serban_hollow_rm", "serban_bare_rm", *(f"serban_{n}_rm" for n in ("ear", "hush", "bless", "snuff")),
         *(f"herald_of_silence_{n}_rm" for n in ("legs", "belfry", "bell", "spire", "armr", "arml")),
         *(f"sawmill_ox_{n}_rm" for n in ("trunk", "head", "saw", "fore", "hind", "sled",)),
         *(f"dune_whale_{n}_rm" for n in ("skull", "jaw", "chest", "mid", "aft", "fluke",)),
         "dune_whale_ridge_rm",
         *(f"ferry_crane_{n}_rm" for n in ("body", "neck", "legs", "wingr", "wingl",)),
         *(f"pit_catcher_{n}_rm" for n in ("stump", "fist", "palm", *(f"{h}_{p}" for h in ("left", "right") for p in ("body", "handr", "handl", "heap")), "body", "handr", "handl", "heap", "thin",)),
         *(f"rift_millstone_{n}_rm" for n in ("dust", "body", "runner", "grain", "legs", "arms",)),
         *(f"rift_winch_{n}_rm" for n in ("legs", "drum", "crane", "seat", "chains",)),
         *(f"rift_mirror_tailor_{n}_rm" for n in ("body", "head", "arms", "legs",)),
         "tailor_reflection_body_rm",
         "tailor_reflection_arms_rm",
         "tailor_reflection_legs_rm",
         *(f"rift_crypt_warden_{n}_rm" for n in ("body", "head", "arms", "legs",)),
         *(f"rift_sluice_root_{n}_rm" for n in ("roots", "house", "head", "arms",)),
         *(f"rift_choir_conductor_{n}_rm" for n in ("body", "head", "arms", "legs",)),
         *(f"rift_tongueless_bell_{n}_rm" for n in ("bell", "legs",)),
         "rift_tongueless_bell_shut_rm",
         "rift_tongueless_bell_shut_legs_rm",
         *(f"rift_veil_fold_{n}_rm" for n in ("cloth", "night", "cowl", "arms", "wreck",)),
         "rift_veil_fold_half_cloth_rm",
         "rift_veil_fold_half_cowl_rm",
         "rift_veil_fold_half_arms_rm",
         "rift_veil_fold_other_cloth_rm",
         "rift_veil_fold_other_cowl_rm",
         "rift_veil_fold_other_arms_rm",
         "velkar_rm", *(f"velkar_{n}_rm" for n in ("arm_r", "arm_l", "skirt", "core", "bell", "palm_r", "palm_l", "wing_r", "wing_l"))}


def write_bodies(bodies, decl: Path, header: str):
    """Writes models, atlases and the item declaration ``decl`` for ``bodies``."""
    MODELS.mkdir(parents=True, exist_ok=True)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    lines = [f"# {l}" if l else "#" for l in header.strip().splitlines()]
    lines.append("items:")
    for b in bodies:
        if b.id not in ROUND:
            b.atlas.img.save(TEXTURES / f"{b.id}.png", optimize=True)
        for fr in b.frames:
            mid = b.model_id(fr)
            p = MODELS / f"{mid.removeprefix('mob_body/')}.json"
            if b.id not in ROUND:
                p.write_text(json.dumps(b.model(fr), indent=1) + "\n", encoding="utf-8")
            lines += [f"  {mid}:            # {b.note}", "    type: model", f"    model: {mid}",
                      f'    textures: {{"0": {{png: item/mob_body/{b.id}.png}}}}',
                      "    tints: [{type: \"minecraft:custom_model_data\", index: 0, default: 16777215}]"]
    decl.parent.mkdir(parents=True, exist_ok=True)
    decl.write_text("\n".join(lines) + "\n", encoding="utf-8")


# ============================================================================================ shells
# part: (uv origin u, v, w, h, d) in the 64x32 humanoid armor layout
HUMANOID = {"head": (0, 0, 8, 8, 8), "hat": (32, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4),
            "arm": (40, 16, 4, 12, 4), "leg": (0, 16, 4, 12, 4)}
# 26.4 WolfModel (texOffs, box dims); the wolf_body layer draws the whole wolf mesh inflated by 0.2
WOLF = {"head": (0, 0, 6, 6, 4), "ear": (16, 14, 2, 2, 1), "nose": (0, 10, 3, 3, 4), "body": (18, 14, 6, 9, 6),
        "mane": (21, 0, 8, 6, 7), "leg": (0, 18, 2, 8, 2), "tail": (9, 18, 2, 8, 2)}
LAYERS = ("humanoid", "humanoid_leggings", "wings", "wolf_body")


def face_rects(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


class Shell:
    """Equipment asset ``resona:mob_<id>``: per-layer 64x32 grids of palette refs (None = transparent)."""

    def __init__(self, ident, note):
        self.id = ident
        self.note = note.strip()
        self.grid = {}

    def _g(self, layer):
        return self.grid.setdefault(layer, [[None] * 64 for _ in range(32)])

    def face(self, layer, part, face, fn, table=HUMANOID):
        """fn(x, y, w, h) -> ref | None, x/y on the face as seen from outside (y = 0 top; for top/bottom y = 0 is
        the front edge)."""
        u, v, w, h = face_rects(*table[part])[face]
        g = self._g(layer)
        for y in range(h):
            for x in range(w):
                r = fn(x, y, w, h)
                if r:
                    g[v + y][u + x] = r
        return self

    def box(self, layer, part, fns, table=HUMANOID):
        """fns: {face: fn} or a single fn(face, x, y, w, h) for all six faces."""
        for f in ("top", "bottom", "right", "front", "left", "back"):
            fn = fns.get(f) if isinstance(fns, dict) else (lambda x, y, w, h, f=f: fns(f, x, y, w, h))
            if fn:
                self.face(layer, part, f, fn, table)
        return self

    def wings(self, fn, front=None):
        """Cloak on the elytra model: back face (36, 2) 10x20, column 0 = shoulder edge, rows from the neck down."""
        g = self._g("wings")
        for y in range(20):
            for x in range(10):
                r = fn(x, y, 10, 20)
                if r:
                    g[2 + y][36 + x] = r
                rf = (front or fn)(x, y, 10, 20)
                if rf:
                    g[2 + y][24 + x] = rf
        return self

    def image(self, layer, pal):
        img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
        px = img.load()
        for y, row in enumerate(self.grid[layer]):
            for x, r in enumerate(row):
                if r:
                    px[x, y] = pal.rgba(r)
        return img

    def sprite_yaml(self, layer):
        refs = sorted({r for row in self.grid[layer] for r in row if r})
        pool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789#$%&*+=?@^~"
        if len(refs) > len(pool):
            raise ValueError(f"{self.id} {layer}: {len(refs)} colours (max {len(pool)})")
        key = {r: pool[i] for i, r in enumerate(refs)}
        lines = [f"# resona:mob_{self.id} - {layer} layer (mob shell, docs/modules/mob_bodies.md).",
                 *[f"# {l}" for l in self.note.splitlines()],
                 "# Generated by tools/pack/art/mob_bodies_*.py; edit there and re-run.", "keys:"]
        lines += [f'  "{key[r]}": {r}' for r in refs]
        lines.append("pixels: |")
        lines += ["  " + "".join(key[r] if r else "." for r in row) for row in self.grid[layer]]
        return "\n".join(lines) + "\n"

    def files(self):
        suffix = {"humanoid": "", "humanoid_leggings": "_legs", "wings": "_wings", "wolf_body": "_wolf"}
        return {layer: f"mob_{self.id}{suffix[layer]}" for layer in LAYERS if layer in self.grid}


def write_shells(shells, decl: Path, header: str):
    SPRITES.mkdir(parents=True, exist_ok=True)
    lines = [f"# {l}" if l else "#" for l in header.strip().splitlines()]
    lines.append("equipment:")
    for s in shells:
        lines.append(f"  mob_{s.id}:")
        for layer, name in s.files().items():
            (SPRITES / f"{name}.yml").write_text(s.sprite_yaml(layer), encoding="utf-8")
            lines.append(f"    {layer}: {{sprite: equipment/{name}}}")
    decl.parent.mkdir(parents=True, exist_ok=True)
    decl.write_text("\n".join(lines) + "\n", encoding="utf-8")


# ============================================================================================ painters
def cloth(lit, base, shade_, weave=None):
    """Plain cloth with a 1 px lit top row and shaded bottom row per face; weave(x, y) -> ref | None overlay."""
    def f(x, y, w, h):
        if weave:
            r = weave(x, y)
            if r:
                return r
        if h >= 4 and y == 0:
            return lit
        if h >= 4 and y == h - 1:
            return shade_
        return base
    return f


def checker(a, b):
    return lambda x, y: a if (x + y) % 2 == 0 else b


# ============================================================================================ previews
def label(img, text, xy, col=(237, 230, 214)):
    try:
        from rpack.mock import McFont
        McFont().draw(img, xy[0], xy[1], text, col)
    except Exception:  # noqa: BLE001 - preview only
        ImageDraw.Draw(img).text(xy, text, fill=col)


def body_sheet(bodies, out: Path, scale=10, size=(240, 240)):
    """One row per body: every frame from the 3/4 front, then side, back and top of the first frame."""
    views = [(25, 225, 0), (0, 90, 0), (25, 45, 0), (70, 200, 0)]
    rows = []
    for b in bodies:
        frames = list(b.frames)
        lo, hi = b.bbox(frames[0])
        ctr = (lo + hi) / 2 - 8
        size_b = float(max(hi - lo))
        sc = scale if b.kind != "rig" else max(3.0, min(scale, 190 / max(1.0, size_b)))
        cells = []
        for fr in frames:
            V = euler_xyz(*views[0]) @ ctr
            cells.append(cm.render(b, fr, views[0], sc, size, center=(V[0], -V[1])))
        for v in views[1:]:
            V = euler_xyz(*v) @ ctr
            cells.append(cm.render(b, frames[0], v, sc, size, center=(V[0], -V[1])))
        rows.append((f"{b.id}  ({', '.join(frames)} | side | back | top)", cells))
    W = max(len(c) for _, c in rows) * size[0]
    sheet = Image.new("RGBA", (W, len(rows) * (size[1] + 14)), (24, 21, 22, 255))
    for r, (title, cells) in enumerate(rows):
        y = r * (size[1] + 14)
        for i, c in enumerate(cells):
            sheet.paste(c, (i * size[0], y + 14))
        label(sheet, title, (4, y + 2))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


def _box_quads(tex, uv, dims, mn, infl, tag, xform=None, mirror=False):
    """preview_armor box quads (+x = entity left, +y up, +z front), optionally transformed per corner."""
    import preview_armor as pa
    qs = pa.quads_for(tex, uv, dims, mn, mirror, infl, tag)
    if xform is None:
        return qs
    out = []
    for corners, normal, rgb, face, t in qs:
        c2 = [xform(p) for p in corners]
        a, b, c = (c2[1][i] - c2[0][i] for i in range(3)), (c2[3][i] - c2[0][i] for i in range(3)), None
        a, b = list(a), list(b)
        n = (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        ln = math.sqrt(sum(v * v for v in n)) or 1
        n = tuple(v / ln for v in n)
        # keep the original facing sense (the cross product of du, dv points inward on some faces)
        n0 = xform_dir(xform, normal)
        if sum(n[i] * n0[i] for i in range(3)) < 0:
            n = tuple(-v for v in n)
        out.append((c2, n0, rgb, face, t))
    return out


def xform_dir(xform, d):
    o = xform((0, 0, 0))
    p = xform(d)
    v = [p[i] - o[i] for i in range(3)]
    ln = math.sqrt(sum(x * x for x in v)) or 1
    return tuple(x / ln for x in v)


def _wolf_part(tex, part, mn_model, pivot, rx, infl, tag, mirror=False):
    """A vanilla WolfModel box: model space (y down, -z front) -> preview space (y up, +z front)."""
    u, v, w, h, d = WOLF[part]
    # local preview-space box of the unrotated part, then rotate in model space around the pivot
    mn = (mn_model[0], -mn_model[1] - h, -mn_model[2] - d)
    cr, sr = math.cos(rx), math.sin(rx)

    def xf(p):
        x, y, z = p[0], -p[1], -p[2]                      # preview local -> model local
        y, z = y * cr - z * sr, y * sr + z * cr            # ModelPart xRot
        x, y, z = x + pivot[0], y + pivot[1], z + pivot[2]
        return (x, 24 - y, -z)                             # model -> preview world (feet at y = 0)
    return _box_quads(tex, (u, v), (w, h, d), mn, infl, tag, xf, mirror)


def wolf_quads(tex, infl, tag):
    q = []
    q += _wolf_part(tex, "head", (-2, -3, -2), (-1, 13.5, -7), 0, infl, tag)
    q += _wolf_part(tex, "ear", (-2, -5, 0), (-1, 13.5, -7), 0, infl, tag)
    q += _wolf_part(tex, "ear", (2, -5, 0), (-1, 13.5, -7), 0, infl, tag)
    q += _wolf_part(tex, "nose", (-0.5, -0.001, -5), (-1, 13.5, -7), 0, infl, tag)
    q += _wolf_part(tex, "body", (-3, -2, -3), (0, 14, 2), math.pi / 2, infl, tag)
    q += _wolf_part(tex, "mane", (-3, -3, -3), (-1, 14, -3), math.pi / 2, infl, tag)
    for piv in ((-2.5, 16, 7), (0.5, 16, 7), (-2.5, 16, -4), (0.5, 16, -4)):
        q += _wolf_part(tex, "leg", (0, 0, -1), piv, 0, infl, tag)
    q += _wolf_part(tex, "tail", (0, 0, -1), (-1, 12, 8), 0.6283185, infl, tag)
    return q


def wolf_sheet(coats, pal, out: Path, base="wolf.png"):
    """Each coat (Shell with a wolf_body layer) on the vanilla wolf: front 3/4, side, back 3/4, top + raw x8."""
    import preview_armor as pa
    under = Image.open(VANILLA / "wolf" / base).convert("RGBA") if (VANILLA / "wolf" / base).exists() else None
    views = [(-35, 12), (-90, 8), (145, 12), (-30, 60)]
    S, size = 12, (300, 240)
    rows = []
    for c in coats:
        tex = c.image("wolf_body", pal)
        quads = (wolf_quads(under, 0, "skin") if under else []) + wolf_quads(tex, 0.2, "armor")
        cells = [pa.render(quads, yaw, pitch, S, size, (40, 36, 38, 255)) for yaw, pitch in views]
        raw = Image.new("RGBA", (64 * 4, 32 * 4), (60, 56, 58, 255))
        raw.alpha_composite(tex.resize((256, 128), Image.NEAREST))
        cells.append(raw)
        rows.append((f"mob_{c.id} wolf_body", cells))
    W = sum(c.width for c in rows[0][1])
    sheet = Image.new("RGBA", (W, len(rows) * (size[1] + 14)), (24, 21, 22, 255))
    for r, (title, cells) in enumerate(rows):
        x, y = 0, r * (size[1] + 14)
        for c in cells:
            sheet.paste(c, (x, y + 14))
            x += c.width
        label(sheet, title, (4, y + 2))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


def humanoid_sheet(shells, pal, heads, out: Path, base="zombie/zombie.png"):
    """Each shell (humanoid + leggings, wings) on the vanilla base body with its 3D head model (``heads``:
    {shell id: Body}). Front, back, side, 3/4 front + 3/4 back."""
    import preview_armor as pa
    skin_path = VANILLA / base
    under = Image.open(skin_path).convert("RGBA") if skin_path.exists() else None
    if under is not None and under.height == 32:          # 64x32 legacy mob skin -> 64x64 with mirrored limbs
        big = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        big.paste(under, (0, 0))
        big.paste(under.crop((40, 16, 56, 32)), (32, 48))
        big.paste(under.crop((0, 16, 16, 32)), (16, 48))
        under = big
    views = [(0, 0), (180, 0), (-90, 0), (-35, 10), (145, 10)]
    S, size = 9, (220, 320)
    rows = []
    for s in shells:
        quads = []
        if under is not None:
            for name, uv, dims, mn, mirror in pa.BASE_BOXES:
                if name == "hat":
                    continue
                quads += pa.quads_for(under, uv, dims, mn, mirror, 0.0, "skin")
        layers = {l: s.image(l, pal) for l in s.grid}
        for slot, layer, part, uv, dims, mn, mirror, infl in pa.ARMOR_BOXES:
            if part in ("head", "hat") or layer not in layers:
                continue
            quads += pa.quads_for(layers[layer], uv, dims, mn, mirror, infl, "armor")
        if "wings" in layers:
            quads += pa.wing_quads(layers["wings"])
        h = heads.get(s.id)
        if h is not None:
            quads += head_quads(h)
        cells = [pa.render(quads, yaw, pitch, S, size, (40, 36, 38, 255)) for yaw, pitch in views]
        rows.append((f"mob_{s.id}", cells))
    W = sum(c.width for c in rows[0][1])
    sheet = Image.new("RGBA", (W, len(rows) * (size[1] + 14)), (24, 21, 22, 255))
    for r, (title, cells) in enumerate(rows):
        x, y = 0, r * (size[1] + 14)
        for c in cells:
            sheet.paste(c, (x, y + 14))
            x += c.width
        label(sheet, title, (4, y + 2))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    return out


def head_quads(b: Body, frame=None):
    """Quads of a 3D head model as worn (display.head scale 1.6 -> 1 unit = 1 skin texel, centre (8, 8, 8) on the
    head centre (0, 28, 0) in preview space; model north = the face = preview +z)."""
    frame = frame or next(iter(b.frames))
    img = b.atlas.img
    k = b.atlas.size / 16
    out = []
    names = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}
    for el in b.frames[frame]:
        f, t = el["from"], el["to"]
        R, o = None, None
        if "rotation" in el:
            R = cm.rot_matrix(el["rotation"]["axis"], el["rotation"]["angle"])
            o = el["rotation"]["origin"]
        for d, fc in el["faces"].items():
            u0, v0, u1, v1 = [int(round(v * k)) for v in fc["uv"]]
            W, H = max(1, u1 - u0), max(1, v1 - v0)
            corners = [[f[i] + (t[i] - f[i]) * cc[i] for i in range(3)] for cc in cm.FACE_CORNERS[d]]
            if R is not None:
                import numpy as np
                corners = [list(R @ (np.array(c, float) - np.array(o, float)) + np.array(o, float)) for c in corners]
            # model -> preview: x' = -(x - 8) (model +x = wearer's left after the head flip), y' = y - 8 + 28, z' = -(z - 8)
            P = [(-(c[0] - 8), c[1] - 8 + 28, -(c[2] - 8)) for c in corners]
            tl, tr, br, bl = P
            for yy in range(H):
                for xx in range(W):
                    px = img.getpixel((u0 + xx, v0 + yy))
                    if px[3] == 0:
                        continue

                    def L(a, bb):
                        top = [tl[i] + (tr[i] - tl[i]) * a for i in range(3)]
                        bot = [bl[i] + (br[i] - bl[i]) * a for i in range(3)]
                        return [top[i] + (bot[i] - top[i]) * bb for i in range(3)]
                    q = [L(xx / W, yy / H), L((xx + 1) / W, yy / H), L((xx + 1) / W, (yy + 1) / H), L(xx / W, (yy + 1) / H)]
                    n = cm.NORMALS[d]
                    if R is not None:
                        import numpy as np
                        n = tuple(R @ np.array(n, float))
                    n = (-n[0], n[1], -n[2])
                    out.append((q, n, px[:3], names[d], "armor"))
    return out
