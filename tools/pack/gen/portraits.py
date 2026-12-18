#!/usr/bin/env python3
"""Dialogue portraits (font ``resona:screen``): ``screen.portrait.<id>``, ``screen.portrait.<id>.<mood>``,
``screen.portrait.generic_<kind>`` and ``screen.portrait.narrator``. docs/modules/npc_presentation.md §6.

    python3 tools/pack/gen/portraits.py --write-decl   rewrite resourcepack/glyphs/portraits.yml from the content
    python3 tools/pack/gen/portraits.py --preview      resourcepack/build/previews/npc_portraits.png (+ per-NPC sheets)
    (the pack build runs ``generate`` for every glyph that portraits.yml declares)

**Portraits are projected from the NPC's skin** so the face in the dialogue is the face in the world
(DESIGN_GUIDE consistency): the mannequin's head and shoulders seen from its front-right, looking down a little.
The camera (``Cam``) frames a close-up with the face as the focal plane: head front 4 px per texel (32x32), the
wearer's right side 1 px per texel of depth (8 px), the head's top plane 4 px (PITCH 0.5), eyes on rows 21-24, the
shoulders below. Every skin texel of the face lands on whole pixels. The figure looks to the right (towards the
dialogue text). Everything the mannequin wears on the head or chest is drawn too: the head item model (hats, 3D
helmets) at its real geometry, worn armour (equipment ``humanoid`` texture) on the body. A head item that covers the
face (a full helmet) gets the smaller ``CAM_HELMET`` so the helmet's silhouette, its outline and the shoulders stay
inside the frame, and no expressions (they would all be the same picture).

Rendering: a z-buffer at 4x supersampling, pooled to 48x48 by the most common sample (palette colours stay
exact). Then, in order: side faces one ramp step darker, top faces one lighter (light from the upper left; the
face is the lit plane the eye goes to); the head's shadow on the upper chest (2 rows); the skin's outer head layer
(hair, hoods, beards) floats 1 px proud of the head's silhouette and drops a 1 px shadow onto the face below it; the
expression, if any; a 1 px ``ink.1`` outline round the figure only; the backdrop is a two-step vertical gradient in
the NPC's region colour (dark below), no pattern. Palette colours only, no translucency.

Before projection the face texels get two portrait-only edits (the world skin is untouched): dark skins (skin_d,
skin_e) are lifted one ramp step on the face plane so dark hair, beards and brows stay apart from the skin
(``lift_dark_face``), and a few busy faces are finished by hand as texel edits (``FACE_FINISH``: bao, gren).

**Expressions** (§6.2) are drawn on the finished portrait at half-texel (2 px) detail over the face plane, as
masks (``MOOD_EYES``, ``MOOD_MOUTH``): smile = a wide open grin and cheeks lifting the lower lids, worry = brows
raised at the middle, drooping outer lids and a small turned-down mouth, angry = brows slanting down to the nose, a
glaring lid line and bared clenched teeth, surprise = high arched brows and a round open mouth. Where a hat brim or
hair hides the skin's brow row the brows are drawn over it; a mouth opens into a beard, never into a face cloth.
Variants are declared for quest givers, the NPCs §6.2 names, and any NPC whose dialogue nodes ask for a ``mood:``.

A hand-finished portrait ``resourcepack/textures/portrait/<id>.png`` (or ``<id>.<mood>.png``), 48x48,
replaces the projection. Keep the 4 px face texel grid when finishing one by hand.

``generic_<kind>``: the kind's role icon redrawn as a 36x36 emblem on the kind colour (§6.3), for an NPC that
has no skin yet. ``narrator``: a bell in a gold ring with two cyan resonance arcs on ``ink.3`` (quest narration).
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from pathlib import Path

import numpy as np
import yaml
from PIL import Image

if __package__ in (None, ""):
    _HERE = Path(__file__).resolve().parent
    sys.path.insert(0, str(_HERE.parent))
    __package__ = "gen"

from .draw import Canvas, bevel_tones  # noqa: E402

SIZE = 48
K = 4                         # supersampling factor
BG_SPLIT = 26                 # first row of the darker backdrop tone
DECL = "glyphs/portraits.yml"
ASCENT = -10                  # top at GUI y 23 (DialogueScreen, Art.PORTRAIT_INNER_X = -56)
DLG_VARIANT, DLG_ASCENT = "dlg", 36    # HUD dialogue box: screen.portrait.<id>@dlg (DialogueGlyphs.PORTRAIT_VARIANT)

MOODS = ["smile", "worry", "angry", "surprise"]
# §6.2: quest givers and the NPCs with many dialogue nodes get every expression
MOOD_NPCS_EXTRA = {"brita", "selma", "mira", "ivan", "zaha", "edel", "seel"}
# Speakers on the dialogue screen that are not NPCs in content/npcs (no entity, so no skin in npc_skins.yml):
# id -> (skin painter below, backdrop region). deckhand: the ferry boatswain of the tutorial (docs/modules/tutorial.md §8.2).
SPEAKERS_EXTRA = {"deckhand": ("deckhand_skin", "lumen_harbor")}

# backdrop per region: (upper, lower) palette refs, both a step or two under the clothes so the figure reads
REGION_BG = {
    "lumen_harbor": ("dye_indigo.2", "dye_indigo.1"),
    "whispering_fields": ("dye_moss.2", "dye_moss.1"),
    "rustwood": ("rust.1", "rust.0"),
    "glass_dunes": ("dye_ochre.1", "dye_ochre.0"),
    "hushed_tundra": ("dye_slate.2", "dye_slate.1"),
    "ashen_mire": ("ash.2", "ash.1"),
    "hollow_deep": ("dye_slate.1", "dye_slate.0"),
    "fallen_belfry": ("bronze.1", "bronze.0"),
}
REGION_BG_DEFAULT = ("ink.4", "ink.3")
KINDS = ["merchant", "facility", "trainer", "rift", "guard", "resident"]
# NpcKind.ofIcon (plugin/src/main/java/gg/resona/npc/model/NpcKind.java)
ICON_KIND = {"merchant": "merchant", "market": "merchant", "blacksmith": "merchant", "banker": "facility",
             "guild": "facility", "guide": "facility", "trainer": "trainer", "rift": "rift", "guard": "guard"}

LAYER_NONE, LAYER_BASE_HEAD, LAYER_OUTER_HEAD, LAYER_BODY, LAYER_ARMOR, LAYER_ITEM = 0, 1, 2, 3, 4, 5
FACE_FRONT, FACE_SIDE, FACE_TOP = 0, 1, 2
TOP_LIGHT = True


class Cam:
    """The portrait camera: px per texel on the head/body front (columns, rows) and per texel of depth (side
    columns, PITCH = screen rise), and where the head's front top-left corner lands (x0 + 8 * side, y0).

    The default frames a head-and-shoulders close-up: the face (the focal plane) is 32x32, 4 px per texel, so an
    expression change of one texel is a 4x4 block and the eyes sit on rows 21-24 of 48 (a little above the middle).
    The camera is nearly frontal (side 1 px per texel of depth, 8 px of the wearer's right side visible) and looks
    down a little (PITCH 0.5: the head's top plane is 4 px, it no longer eats a third of the frame). The figure
    looks right, towards the dialogue text, with 5 px of looking room. A big head item (a full helmet) gets a
    smaller camera so its silhouette and the shoulders sit inside the frame (``framing``)."""

    def __init__(self, front=4, side=1, row=4, pitch=0.5, x0=2, y0=5):
        self.front, self.side, self.row, self.pitch, self.x0, self.y0 = front, side, row, pitch, x0, y0

    def shifted(self, dx=0, dy=0):
        return Cam(self.front, self.side, self.row, self.pitch, self.x0 + dx, self.y0 + dy)

    @property
    def fx(self):
        """x of the head front's left edge (texel column 0 of the face)."""
        return self.x0 + 8 * self.side

    @property
    def fy(self):
        """y of the head front's top edge (texel row 0 of the face)."""
        return self.y0


CAM = Cam()
# head-item framings (docs/modules/npc_presentation.md §6.1): a helmet that is wider and taller than the head
# would fill the frame at the face scale and lose the outline, the backdrop and the shoulders
CAM_HELMET = Cam(front=2, side=1, row=2, pitch=0.5, x0=12, y0=18)   # seel: helmet, pauldrons and chest; the plume tip
                                                                     # leaves the frame


# ============================================================================================ palette helpers

class Ramps:
    def __init__(self, pal):
        self.pal = pal
        self.where = {}
        for name, ramp in pal.ramps.items():
            for i, c in enumerate(ramp):
                self.where.setdefault(tuple(c), (name, i))

    def step(self, rgb, n=-1):
        """The colour n steps along its ramp (negative = darker), clamped to the ramp."""
        rgb = tuple(int(v) for v in rgb[:3])
        w = self.where.get(rgb)
        if w is None:
            rgb = self.pal.nearest(rgb)
            w = self.where[tuple(rgb)]
        name, i = w
        ramp = self.pal.ramps[name]
        return tuple(ramp[max(0, min(len(ramp) - 1, i + n))])

    def ramp_of(self, rgb):
        w = self.where.get(tuple(int(v) for v in rgb[:3]))
        return w[0] if w else None


# ============================================================================================ content

def _content_root(root: Path) -> Path:
    return root / "plugin" / "src" / "main" / "resources" / "content"


def load_npcs(root: Path) -> dict:
    """content/npcs/*.yml -> id -> raw map (only maps with a name)."""
    out = {}
    for p in sorted((_content_root(root) / "npcs").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for k, v in data.items():
            if isinstance(v, dict) and "name" in v:
                out[str(k)] = v
    return out


def load_dialogues(root: Path) -> dict:
    out = {}
    for p in sorted((_content_root(root) / "dialogues").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for k, v in data.items():
            if isinstance(v, dict):
                out[str(k)] = v
    return out


def quest_npcs(root: Path) -> set:
    """NPC ids quests point at (giver, turn_in, talk objective npc)."""
    ids = set()

    def walk(o):
        if isinstance(o, dict):
            for k, v in o.items():
                if k in ("giver", "turn_in", "npc") and isinstance(v, str):
                    ids.add(v)
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)
    for p in sorted((_content_root(root) / "quests").glob("**/*.yml")):
        with open(p, encoding="utf-8") as f:
            walk(yaml.safe_load(f) or {})
    return ids


def used_moods(npcs: dict, dialogues: dict) -> set:
    """(portrait id, mood) pairs the dialogues ask for."""
    out = set()
    for did, d in dialogues.items():
        owner = d.get("npc")
        if owner is None:
            owner = next((i for i, n in npcs.items() if n.get("dialogue") == did), None)
        for node in (d.get("nodes") or {}).values():
            if not isinstance(node, dict) or not node.get("mood"):
                continue
            who = node.get("speaker") or owner
            if who in npcs:
                out.add((portrait_id(who, npcs[who]), str(node["mood"])))
    return out


def portrait_id(nid: str, n: dict) -> str:
    return str(n.get("portrait") or nid)


def kind_of(n: dict) -> str:
    icon = n.get("icon")
    return ICON_KIND.get(str(icon), "resident") if icon else "resident"


def speakers(npcs: dict, dialogues: dict, quests: set) -> list:
    """NPCs that appear on the dialogue screen: own a dialogue, speak in one, or are quest NPCs."""
    ids = {i for i, n in npcs.items() if n.get("dialogue")}
    for d in dialogues.values():
        if d.get("npc") in npcs:
            ids.add(d["npc"])
        for node in (d.get("nodes") or {}).values():
            if isinstance(node, dict) and node.get("speaker") in npcs:
                ids.add(node["speaker"])
    ids |= {q for q in quests if q in npcs}
    return sorted(ids)


def load_skins(rp: Path) -> dict:
    p = rp / "npc_skins.yml"
    if not p.exists():
        return {}
    with open(p, encoding="utf-8") as f:
        return (yaml.safe_load(f) or {}).get("skins") or {}


def expected_glyphs(root: Path) -> tuple[list, dict]:
    """What portraits.yml should declare: [(glyph name, gen id)], plus context."""
    rp = root / "resourcepack"
    npcs, dialogues = load_npcs(root), load_dialogues(root)
    quests = quest_npcs(root)
    skins = load_skins(rp)
    talk = speakers(npcs, dialogues, quests)
    moods = used_moods(npcs, dialogues)
    out = []
    for nid in talk:
        pid = portrait_id(nid, npcs[nid])
        has_art = nid in skins or (rp / "textures" / "portrait" / f"{pid}.png").exists()
        if not has_art:
            continue
        out.append((f"screen.portrait.{pid}", f"portrait/{pid}"))
        want = set()
        if hidden_face(root, npcs[nid]) and not (rp / "textures" / "portrait" / f"{pid}.png").exists():
            continue          # a full helmet: every expression would be the same picture
        if nid in quests or nid in MOOD_NPCS_EXTRA:
            want |= set(MOODS)
        want |= {m for (p, m) in moods if p == pid and m in MOODS}
        for m in MOODS:
            if m in want:
                out.append((f"screen.portrait.{pid}.{m}", f"portrait/{pid}/{m}"))
    for sid in SPEAKERS_EXTRA:
        out.append((f"screen.portrait.{sid}", f"portrait/{sid}"))
    for k in KINDS:
        out.append((f"screen.portrait.generic_{k}", f"portrait/generic_{k}"))
    out.append(("screen.portrait.narrator", "portrait/narrator"))
    return out, dict(npcs=npcs, dialogues=dialogues, quests=quests, skins=skins, talk=talk, moods=moods)


def hidden_face(root: Path, n: dict) -> bool:
    """The NPC wears a head item that covers its face (a full helmet), from the item model alone."""
    rp = root / "resourcepack"
    h = (n.get("equipment") or {}).get("head")
    if not isinstance(h, dict):
        return False
    items = _items_index(rp)
    model_id = str(h["model"]) if h.get("model") else (f"armor/{h['item']}" if h.get("item") else None)
    e = items.get(model_id) if model_id else None
    if e is None or e.get("type", "model") != "model":
        return False
    mp = rp / "models" / (str(e.get("model", model_id)) + ".json")
    if not mp.exists():
        return False
    with open(mp, encoding="utf-8") as f:
        return covers_face(json.load(f))


def write_decl(root: Path):
    glyphs, _ = expected_glyphs(root)
    lines = [
        "# Dialogue portraits (docs/modules/npc_presentation.md §6), font resona:screen, 48x48, drawn at GUI x -56, y 23",
        "# inside screen.portrait.frame. WRITTEN by `python3 tools/pack/gen/portraits.py --write-decl` from the content",
        "# (NPCs on the dialogue screen that have a skin or a hand-finished portrait; expressions for quest NPCs, the",
        "# NPCs §6.2 names and every mood: a dialogue node asks for). Drawings: tools/pack/gen/portraits.py.",
        "# screen.portrait.unknown stays in screen.yml (screen art); the plugin never reaches it for an NPC speaker.",
        "# variants: @dlg is the HUD dialogue box's copy (font resona:screen_dlg, ascent 36, docs/modules/hud_dialogue.md",
        "# §5.3); the build points it at the same texture.",
        "font: screen",
        f"defaults: {{ascent: {ASCENT}}}",
        f"variants: {{{DLG_VARIANT}: {{ascent: {DLG_ASCENT}}}}}",
        "glyphs:",
    ]
    for name, gid in glyphs:
        lines.append(f"  {name}: {{gen: {gid}}}")
    (root / "resourcepack" / DECL).write_text("\n".join(lines) + "\n", encoding="utf-8")
    return len(glyphs)


# ============================================================================================ model sources

def _items_index(rp: Path) -> dict:
    """item model id -> entry of resourcepack/items/*.yml"""
    out = {}
    for p in sorted((rp / "items").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for k, v in (data.get("items") or {}).items():
            if isinstance(v, dict):
                out[str(k)] = v
    return out


def _equipment_index(rp: Path) -> dict:
    out = {}
    for p in sorted((rp / "equipment").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for k, v in (data.get("equipment") or {}).items():
            if isinstance(v, dict):
                out[str(k)] = v
    return out


def _content_items(root: Path) -> dict:
    out = {}
    for p in sorted((_content_root(root) / "items").glob("*.yml")):
        with open(p, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        for k, v in data.items():
            if isinstance(v, dict):
                out[str(k)] = v
    return out


class Sources:
    """Resolves textures the way the build does (png under resourcepack/textures, sprites) and records use."""

    def __init__(self, ctx):
        self.ctx = ctx
        self.rp = ctx.rp
        self.items = _items_index(self.rp)
        self.equipment = _equipment_index(self.rp)
        self.content_items = _content_items(ctx.root)

    def image(self, spec):
        if isinstance(spec, dict) and "png" in spec:
            path = self.rp / "textures" / spec["png"]
            self.ctx.used_textures.add(spec["png"])
            return Image.open(path).convert("RGBA")
        if isinstance(spec, dict) and "sprite" in spec:
            return self.ctx.sprite(spec["sprite"]).convert("RGBA")
        return None

    def head_model(self, model_id):
        """(model json, {tex key: image}) of a head item model, or None."""
        e = self.items.get(model_id)
        if e is None or e.get("type", "model") != "model":
            return None
        mp = self.rp / "models" / (str(e.get("model", model_id)) + ".json")
        if not mp.exists():
            return None
        with open(mp, encoding="utf-8") as f:
            m = json.load(f)
        texs = {}
        for key, spec in (e.get("textures") or {}).items():
            img = self.image(spec)
            if img is not None:
                texs[str(key)] = img
        return m, texs

    def worn(self, n: dict):
        """(head item model id or None, humanoid equipment image for the chest or None, humanoid image for the head)."""
        eq = n.get("equipment") or {}
        head_model, chest_tex, head_tex = None, None, None
        h = eq.get("head")
        if isinstance(h, dict):
            if h.get("model"):
                head_model = str(h["model"])
            elif h.get("item"):
                iid = str(h["item"])
                model = f"armor/{iid}"
                e = self.items.get(model)
                if e is not None and e.get("icon") is not None:      # select on display context: 3D head item
                    head_model = model
                else:
                    asset = (self.content_items.get(iid) or {}).get("equipment_asset")
                    head_tex = self._humanoid(asset)
        c = eq.get("chest")
        if isinstance(c, dict) and c.get("item"):
            asset = (self.content_items.get(str(c["item"])) or {}).get("equipment_asset")
            chest_tex = self._humanoid(asset)
        return head_model, chest_tex, head_tex

    def _humanoid(self, asset):
        if not asset:
            return None
        e = self.equipment.get(str(asset))
        if not e or "humanoid" not in e:
            return None
        return self.image(e["humanoid"])


# ============================================================================================ projection

def proj(l, t, d, cam):
    """Portrait pixel of a point in head texel space: l = 0..8 from the wearer's right edge of the head,
    t = rows down from the head top, d = depth behind the head front. A parallel projection: front columns
    ``cam.front`` px, rows ``cam.row`` px, depth ``cam.side`` px left and ``cam.pitch`` px up."""
    return cam.fx + cam.front * l - cam.side * d, cam.y0 + cam.row * t - cam.pitch * d


def depth(l, t, d, cam):
    # the view direction (side, pitch, front) is the null space of the projection: larger = farther
    return cam.side * l + cam.pitch * t + cam.front * d


class Raster:
    def __init__(self, cam):
        self.cam = cam
        W = H = SIZE * K
        self.rgb = np.zeros((H, W, 3), dtype=np.uint8)
        self.z = np.full((H, W), np.inf)
        self.layer = np.zeros((H, W), dtype=np.int8)
        self.face = np.zeros((H, W), dtype=np.int8)
        cs = (np.arange(W) + 0.5) / K
        self.gx, self.gy = np.meshgrid(cs, cs)

    def quad(self, o, du, dv, tex, layer, face, bias=0.0):
        """Textured parallelogram: o = texel (0, 0) corner, du/dv = 3D step per texel column/row,
        tex = (rows, cols, 4) uint8."""
        rows, cols = tex.shape[:2]
        if rows == 0 or cols == 0 or not tex[..., 3].any():
            return
        p0 = np.array(proj(*o, self.cam))
        pu = np.array(proj(*(np.add(o, du)), self.cam)) - p0
        pv = np.array(proj(*(np.add(o, dv)), self.cam)) - p0
        det = pu[0] * pv[1] - pu[1] * pv[0]
        if abs(det) < 1e-9:
            return
        corners = [p0, p0 + pu * cols, p0 + pv * rows, p0 + pu * cols + pv * rows]
        xs = [c[0] for c in corners]
        ys = [c[1] for c in corners]
        i0, i1 = max(0, int(np.floor(min(xs) * K))), min(SIZE * K, int(np.ceil(max(xs) * K)) + 1)
        j0, j1 = max(0, int(np.floor(min(ys) * K))), min(SIZE * K, int(np.ceil(max(ys) * K)) + 1)
        if i0 >= i1 or j0 >= j1:
            return
        gx = self.gx[j0:j1, i0:i1] - p0[0]
        gy = self.gy[j0:j1, i0:i1] - p0[1]
        a = (gx * pv[1] - gy * pv[0]) / det
        b = (pu[0] * gy - pu[1] * gx) / det
        inside = (a >= 0) & (a < cols) & (b >= 0) & (b < rows)
        ai = np.clip(np.floor(a).astype(int), 0, cols - 1)
        bi = np.clip(np.floor(b).astype(int), 0, rows - 1)
        texel = tex[bi, ai]
        inside &= texel[..., 3] >= 128
        z0 = depth(*o, self.cam)
        zu = depth(*du, self.cam)
        zv = depth(*dv, self.cam)
        z = z0 + a * zu + b * zv - bias
        sub = self.z[j0:j1, i0:i1]
        win = inside & (z < sub)
        if not win.any():
            return
        sub[win] = z[win]
        self.rgb[j0:j1, i0:i1][win] = texel[..., :3][win]
        self.layer[j0:j1, i0:i1][win] = layer
        self.face[j0:j1, i0:i1][win] = face

    def pooled(self):
        """48x48 (rgb, alpha mask, layer, face) by the most common sample per pixel."""
        rgb = np.zeros((SIZE, SIZE, 3), dtype=np.uint8)
        alpha = np.zeros((SIZE, SIZE), dtype=bool)
        layer = np.zeros((SIZE, SIZE), dtype=np.int8)
        face = np.zeros((SIZE, SIZE), dtype=np.int8)
        for j in range(SIZE):
            for i in range(SIZE):
                bl = self.layer[j * K:(j + 1) * K, i * K:(i + 1) * K].ravel()
                filled = bl != LAYER_NONE
                if filled.sum() * 2 < K * K:
                    continue
                cols = self.rgb[j * K:(j + 1) * K, i * K:(i + 1) * K].reshape(-1, 3)[filled]
                fl = self.face[j * K:(j + 1) * K, i * K:(i + 1) * K].ravel()[filled]
                ll = bl[filled]
                keys = [tuple(c) for c in cols]
                best = Counter(keys).most_common(1)[0][0]
                k = keys.index(best)
                rgb[j, i] = best
                alpha[j, i] = True
                layer[j, i] = ll[k]
                face[j, i] = fl[k]
        return rgb, alpha, layer, face


# skin boxes in head texel space: name, uv, (w, h, d) texels, (l0, t0, d0) min corner, layer, bias
def skin_boxes(slim: bool):
    a = 3 if slim else 4
    return [
        ("head", (0, 0), (8, 8, 8), (0, 0, 0), LAYER_BASE_HEAD, 0.0),
        ("hat", (32, 0), (8, 8, 8), (0, 0, 0), LAYER_OUTER_HEAD, 0.01),
        ("body", (16, 16), (8, 12, 4), (0, 8, 2), LAYER_BODY, 0.0),
        ("jacket", (16, 32), (8, 12, 4), (0, 8, 2), LAYER_BODY, 0.01),
        ("rarm", (40, 16), (a, 12, 4), (-a, 8, 2), LAYER_BODY, 0.0),
        ("rsleeve", (40, 32), (a, 12, 4), (-a, 8, 2), LAYER_BODY, 0.01),
        ("larm", (32, 48), (a, 12, 4), (8, 8, 2), LAYER_BODY, 0.0),
        ("lsleeve", (48, 48), (a, 12, 4), (8, 8, 2), LAYER_BODY, 0.01),
    ]


def box_faces(r: Raster, tex: np.ndarray, uv, dims, mn, layer, bias):
    """Front (south) and wearer's right (west) faces of a player-model box."""
    u, v = uv
    w, h, dd = dims
    l0, t0, d0 = mn
    front = tex[v + dd:v + dd + h, u + dd:u + dd + w]
    r.quad((l0, t0, d0), (1, 0, 0), (0, 1, 0), front, layer, FACE_FRONT, bias)
    side = tex[v + dd:v + dd + h, u:u + dd]
    r.quad((l0, t0, d0 + dd), (0, 0, -1), (0, 1, 0), side, layer, FACE_SIDE, bias)
    if r.cam.pitch:
        top = tex[v:v + dd, u + dd:u + dd + w]
        r.quad((l0, t0, d0 + dd), (1, 0, 0), (0, 0, -1), top, layer, FACE_TOP, bias)


# block model face corners (from, to) -> texel (0, 0) corner, u step dir, v step dir (model axes)
_MC_FACE = {
    "north": (lambda f, t: (t[0], t[1], f[2]), (-1, 0, 0), (0, -1, 0)),
    "east": (lambda f, t: (t[0], t[1], t[2]), (0, 0, -1), (0, -1, 0)),
    "up": (lambda f, t: (f[0], t[1], f[2]), (1, 0, 0), (0, 0, 1)),
}


def item_faces(r: Raster, model, texs):
    """A head item model at its head display scale (CustomHeadLayer: item unit = 0.625 * scale texels, model
    centre at the head centre, model north = forward, model east = the wearer's right). Only the faces turned to
    the camera (north, east) are drawn; up/down are edge-on without pitch."""
    disp = (model.get("display") or {}).get("head") or {}
    sc = 0.625 * float((disp.get("scale") or [1, 1, 1])[0])
    tr = [float(c) * 0.625 for c in (disp.get("translation") or [0, 0, 0])]

    def P(q):
        x = (q[0] - 8) * sc + tr[0]
        y = (q[1] - 8) * sc + tr[1]
        z = (q[2] - 8) * sc + tr[2]
        return (4 - x, 4 - y, 4 + z)

    def V(dv):
        return (-dv[0] * sc, -dv[1] * sc, dv[2] * sc)
    for el in model.get("elements", []):
        f, t = el["from"], el["to"]
        for name, fd in (el.get("faces") or {}).items():
            if name not in _MC_FACE or (name == "up" and not r.cam.pitch):
                continue
            img = texs.get(str(fd.get("texture", "#0")).lstrip("#"))
            if img is None:
                continue
            arr = np.asarray(img)
            tw = arr.shape[1] / 16.0
            th = arr.shape[0] / 16.0
            u0, v0, u1, v1 = fd.get("uv", [0, 0, 16, 16])
            cu0, cu1 = int(round(min(u0, u1) * tw)), int(round(max(u0, u1) * tw))
            cv0, cv1 = int(round(min(v0, v1) * th)), int(round(max(v0, v1) * th))
            sub = arr[cv0:cv1, cu0:cu1]
            if u1 < u0:
                sub = sub[:, ::-1]
            if v1 < v0:
                sub = sub[::-1, :]
            if fd.get("rotation"):
                sub = np.rot90(sub, -int(fd["rotation"]) // 90)
            rows, cols = sub.shape[:2]
            if rows == 0 or cols == 0:
                continue
            corner, du, dv = _MC_FACE[name]
            span_u = abs(t[2] - f[2]) if name == "east" else abs(t[0] - f[0])
            span_v = abs(t[2] - f[2]) if name == "up" else abs(t[1] - f[1])
            o = P(corner(f, t))
            stepu = V(tuple(c * span_u / cols for c in du))
            stepv = V(tuple(c * span_v / rows for c in dv))
            r.quad(o, stepu, stepv, np.ascontiguousarray(sub), LAYER_ITEM,
                   {"north": FACE_FRONT, "east": FACE_SIDE, "up": FACE_TOP}[name], 0.0)


def head_overhang(model) -> float:
    """Rows of the head item above the head top (texels), 0 for none."""
    disp = (model.get("display") or {}).get("head") or {}
    sc = 0.625 * float((disp.get("scale") or [1, 1, 1])[0])
    ty = float((disp.get("translation") or [0, 0, 0])[1]) * 0.625
    top = max((max(e["from"][1], e["to"][1]) for e in model.get("elements", [])), default=8)
    return max(0.0, (top - 8) * sc + ty - 4)


# ============================================================================================ face (texel space)

FX, FY, HX = 8, 8, 40          # skin texture: base head front at (8, 8), outer head front at (40, 8)
DARK_SKINS = ("skin_d", "skin_e")


class Face:
    """What the expressions need to know about a skin's face (base head front, 8x8 texels): its skin ramp, the
    plain skin colour, the brow and mouth cells and colours. Rows: brows 3, eyes 4, mouth 6 (every RESONA skin)."""

    def __init__(self, skin: Image.Image, ramps: Ramps):
        a = np.asarray(skin.convert("RGBA"))
        self.ok = False
        base = {(x, y): tuple(int(v) for v in a[FY + y, FX + x, :3]) for x in range(8) for y in range(8)}
        self.covered = {(x, y) for x in range(8) for y in range(8) if a[FY + y, HX + x, 3] >= 128}
        counts = Counter()
        for (x, y), c in base.items():
            r = ramps.ramp_of(c)
            if y >= 2 and r and r.startswith("skin_"):
                counts[r] += 1
        if not counts:
            return
        self.ok = True
        self.ramp = counts.most_common(1)[0][0]
        self.S = [tuple(c) for c in ramps.pal.ramps[self.ramp]]
        self.base = base

        def skin(c):
            return ramps.ramp_of(c) == self.ramp
        self.is_skin = skin
        self.plain = base[(3, 5)] if skin(base[(3, 5)]) else self.S[2]
        line = skin(base[(3, 3)]) or skin(base[(4, 3)])      # brows are a feature on a skin row, not a fringe
        self.brow_cells = {(x, 3) for x in (1, 2, 5, 6) if line and not skin(base[(x, 3)])
                           and (x, 3) not in self.covered}
        brows = sorted((base[c] for c in self.brow_cells), key=_lum)
        self.brow = brows[0] if brows else self.S[0]
        # the mouth: non-skin cells on row 6 (lips, a dark line, buck teeth) or the darkest skin step there; a
        # beard is a mouth only between skin cells (hair_* cells at the corners are beard)
        self.mouth_cells = {(x, 6) for x in (2, 3, 4, 5) if (x, 6) not in self.covered
                            and (base[(x, 6)] == self.S[0] or (not skin(base[(x, 6)])
                                 and not (ramps.ramp_of(base[(x, 6)]) or "").startswith("hair_")))}
        mouths = sorted((base[c] for c in self.mouth_cells), key=_lum)
        self.mouth = mouths[0] if mouths else self.S[0]
        if _lum(self.mouth) > _lum(self.S[1]) or self.ramp in DARK_SKINS:
            self.mouth = self.S[0]
        # a beard or a face cloth over the mouth: the mouth is drawn into it (teeth and the dark of the mouth)
        self.beard = not any(skin(base[(x, 6)]) or (x, 6) in self.mouth_cells for x in (3, 4))


def _lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def lift_dark_face(skin: Image.Image, ramps: Ramps) -> Image.Image:
    """Readability of dark skin next to dark hair (DESIGN_GUIDE readability): the face plane, lit from the upper
    left, is one ramp step lighter than in the skin texture. On skin_d and skin_e every skin cell of the base head
    front goes up one step (the top step stays), so the face plane sits a step above the side of the head (which
    ``finish`` shades a step down) and clear of near-black hair and beards. The skin keeps its ramp, so its tone
    does not change, and the world skin is untouched. Any skin: a cell of the darkest step that touches near-black
    hair or beard goes up one step too, so brows, beard and mouth stay apart from the skin."""
    face = Face(skin, ramps)
    if not face.ok:
        return skin
    a = np.asarray(skin.convert("RGBA")).copy()
    S = face.S
    dark = face.ramp in DARK_SKINS
    for (x, y), c in face.base.items():
        if (x, y) in face.covered or not face.is_skin(c):
            continue
        i = S.index(c) if c in S else None
        if i is None:
            continue
        up = dark
        if not up and i == 0:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                n = face.base.get((x + dx, y + dy))
                if n is not None and not face.is_skin(n) and _lum(n) < 50:
                    up = True
        if up:
            a[FY + y, FX + x, :3] = S[min(len(S) - 1, i + 1)]
    return Image.fromarray(a, "RGBA")


# Hand-finished face texels (docs/modules/npc_presentation.md §6.1 allows hand finishing). Kept as texel edits of the
# skin's face, not as a fixed PNG, so the expressions are drawn from the same face and a skin change still flows
# into the portrait. (x, y) = cell of the base head front (0..7), value = palette ref.
# bao (pipe, moustache, beard) and gren (miner's helmet with goggles, beard): grey pupils on grey eye whites under
# grey brows next to a grey beard broke into texel noise; the eyes become linen whites with near-black pupils, the
# beard takes one tone with one lit step, and a dark mouth line parts moustache or lip from the beard.
FACE_FINISH = {
    "bao": {(1, 4): "dye_linen.3", (2, 4): "hair_dark.0", (5, 4): "hair_dark.0", (6, 4): "dye_linen.3",
            (5, 5): "hair_grey.1", (7, 5): "hair_grey.2",
            (3, 6): "skin_d.0", (4, 6): "skin_d.0",
            (1, 7): "hair_grey.2", (2, 7): "hair_grey.2", (3, 7): "hair_grey.2", (4, 7): "hair_grey.2"},
    "gren": {(1, 4): "dye_linen.3", (2, 4): "hair_dark.0", (5, 4): "hair_dark.0", (6, 4): "dye_linen.3",
             (6, 2): "skin_d.1", (0, 6): "hair_grey.2", (1, 6): "hair_grey.2", (6, 6): "hair_grey.2",
             (7, 6): "hair_grey.2", (3, 6): "skin_d.0", (4, 6): "skin_d.0",
             (0, 7): "hair_grey.2", (1, 7): "hair_grey.2", (4, 7): "hair_grey.2", (5, 7): "hair_grey.2",
             (6, 7): "hair_grey.2", (7, 7): "hair_grey.2"},
}


def finish_face(skin: Image.Image, pid: str, pal) -> Image.Image:
    edits = FACE_FINISH.get(pid)
    if not edits:
        return skin
    a = np.asarray(skin.convert("RGBA")).copy()
    for (x, y), ref in edits.items():
        a[FY + y, FX + x, :3] = pal.rgb(ref)
        a[FY + y, FX + x, 3] = 255
    return Image.fromarray(a, "RGBA")


# ============================================================================================ expressions (portrait pixels)
#
# §6.2. Drawn on the finished portrait over the face plane at 2 px (half a texel) detail, so a change of mood is a
# shape a player reads at GUI scale 2 from a glance: brows (or, where a hat or hair hides them, the eyelids carry
# the brow line), the eyes (lids, lower lids raised by the cheeks) and the mouth. Masks are in face pixels
# (u 0..31 across the face front, v 0..31 down from its top edge): the brow/eye mask covers the viewer's left half and
# is mirrored for the right eye; the mouth mask is the full width.
#   s plain skin (clears a brow or mouth cell of the skin only)   b brow colour      k lid (darkest skin step)
#   h cheek light (lightest skin step)   m mouth (the skin's own mouth colour or the darkest step)
#   d inside of the mouth (ink.1)   t teeth (dye_linen.3)   l lip (shaded skin step)   . keep
MOOD_EYES = {      # rows v 8..21, columns u 0..15
    "smile": [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "....hh....hh....",
        "....hhhhhhhh....",
        "................",
        "................",
    ],
    "worry": [
        "................",
        "...........bb...",
        "......ssssbbb...",
        "....ssssbbbbs...",
        "....bbbbbbss....",
        "...bbbbssss.....",
        "................",
        "................",
        "....kkkk........",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "angry": [
        "................",
        "................",
        "...bb...........",
        "...bbbbsssss....",
        "....bbbbbbss....",
        "....ssbbbbbbb...",
        "........bbbbbb..",
        "........kkkkk...",
        "..........kk....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "surprise": [
        "......bbbb......",
        "....bbbbbbbb....",
        "...bb......bb...",
        "....ssssssss....",
        "....ssssssss....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
}
MOOD_EYES_V0 = 8
MOOD_MOUTH = {     # rows v 20..31, columns u 0..31
    "smile": [
        "................................",
        "................................",
        "................................",
        "................................",
        "......mm................mm......",
        "......mmmmmmmmmmmmmmmmmmmm......",
        ".......mmttttttttttttttmm.......",
        "........mmttttttttttttmm........",
        "..........mmmmmmmmmmmm..........",
        "................................",
        "................................",
        "................................",
    ],
    "worry": [
        "................................",
        "................................",
        "................................",
        "................................",
        "................................",
        "............mmmmmmmm............",
        "..........mmmmmmmmmmmm..........",
        "..........mm........mm..........",
        "................................",
        "................................",
        "................................",
        "................................",
    ],
    "angry": [
        "................................",
        "................................",
        "................................",
        "................................",
        "........mmmmmmmmmmmmmmmm........",
        "........mttttttttttttttm........",
        "........mmmmmmmmmmmmmmmm........",
        ".......mm..............mm.......",
        "................................",
        "................................",
        "................................",
        "................................",
    ],
    "surprise": [
        "................................",
        "................................",
        "................................",
        "................................",
        ".............mmmmmm.............",
        "............mddddddm............",
        "............mddddddm............",
        "............mddddddm............",
        "............mddddddm............",
        ".............mmmmmm.............",
        "................................",
        "................................",
    ],
}
MOOD_MOUTH_V0 = 20


def draw_mood(out, layer, face_of, cam: Cam, f: Face, mood: str, pal, ramps: Ramps):
    """Paints the expression ``mood`` over the face plane of a rendered portrait (in place). Mouth cells and brow
    cells of the skin are cleared to plain skin first where the mask says so; paint lands on the visible face
    front only (never on a hat model or the body), except brows, which also go over hair and a hat brim that hides
    the skin's own brow row."""
    if not f.ok or mood not in MOOD_EYES:
        return
    assert cam.front == 4 and cam.row == 4, "expressions are drawn at the face scale (4 px per texel)"
    fx, fy = cam.fx, cam.fy
    col = {"b": f.brow, "k": f.S[0], "h": f.S[-1], "m": f.mouth, "d": pal.rgb("ink.1"),
           "t": pal.rgb("dye_linen.3"), "l": f.S[1]}

    def put(u, v, ch):
        if ch == "." or not (0 <= u < 32 and 0 <= v < 32):
            return
        x, y = fx + u, fy + v
        if not (0 <= x < SIZE and 0 <= y < SIZE) or face_of[y, x] != FACE_FRONT:
            return
        ly = layer[y, x]
        cell = (u // 4, v // 4)
        if ch == "s":
            if ly == LAYER_BASE_HEAD and (cell in f.brow_cells or cell in f.mouth_cells):
                out[y, x] = f.plain
            return
        if ch == "b":
            if ly in (LAYER_BASE_HEAD, LAYER_OUTER_HEAD, LAYER_ITEM):
                out[y, x] = col["b"] if _lum(tuple(out[y, x])) - _lum(col["b"]) > 18 else ramps.step(col["b"], -1)
            return
        # a mouth may open into a beard on the outer layer, never into a face cloth or a mask
        if ly == LAYER_BASE_HEAD or (ly == LAYER_OUTER_HEAD and ch in "mdtl"
                                     and (ramps.ramp_of(tuple(out[y, x])) or "").startswith("hair_")):
            out[y, x] = col[ch]

    # the mouth cells of the skin go first (a new mouth replaces the old one)
    if not f.beard:
        for (cx, cy) in f.mouth_cells:
            for v in range(cy * 4, cy * 4 + 4):
                for u in range(cx * 4, cx * 4 + 4):
                    put(u, v, "s")
    for j, row in enumerate(MOOD_EYES[mood]):
        v = MOOD_EYES_V0 + j
        for u, ch in enumerate(row):
            put(u, v, ch)
            put(31 - u, v, ch)
    for j, row in enumerate(MOOD_MOUTH[mood]):
        v = MOOD_MOUTH_V0 + j
        for u, ch in enumerate(row):
            if f.beard and ch == "m":
                ch = "d"          # a dark line in a beard is lost: the mouth opens into it
            put(u, v, ch)


# ============================================================================================ portrait

def render_figure(skin: Image.Image, slim: bool, cam: Cam, head_item=None, chest_tex=None, head_tex=None):
    r = Raster(cam)
    tex = np.asarray(skin.convert("RGBA"))
    for name, uv, dims, mn, layer, bias in skin_boxes(slim):
        box_faces(r, tex, uv, dims, mn, layer, bias)
    if chest_tex is not None:
        at = np.asarray(chest_tex.convert("RGBA"))
        a = 3 if slim else 4
        box_faces(r, at, (16, 16), (8, 12, 4), (0, 8, 2), LAYER_ARMOR, 0.03)
        box_faces(r, at, (40, 16), (4, 12, 4), (-a, 8, 2), LAYER_ARMOR, 0.03)
        box_faces(r, at, (40, 16), (4, 12, 4), (8, 8, 2), LAYER_ARMOR, 0.03)
    if head_tex is not None:
        at = np.asarray(head_tex.convert("RGBA"))
        box_faces(r, at, (0, 0), (8, 8, 8), (0, 0, 0), LAYER_OUTER_HEAD, 0.03)
    if head_item is not None:
        item_faces(r, *head_item)
    return r.pooled()


def finish(rgb, alpha, layer, face, pal, bg, post=None) -> Image.Image:
    """Light, shadows, the outer layer's 1 px, ``post(out, layer, face)`` (the expression), outline, backdrop."""
    ramps = Ramps(pal)
    out = rgb.copy()
    # light from the upper left: top faces one step lighter, side faces one step darker
    for j in range(SIZE):
        for i in range(SIZE):
            if alpha[j, i] and face[j, i] == FACE_SIDE:
                out[j, i] = ramps.step(out[j, i], -1)
            elif alpha[j, i] and face[j, i] == FACE_TOP and TOP_LIGHT:
                out[j, i] = ramps.step(out[j, i], +1)
    # the head's contact shadow on the chest and shoulders: 2 rows under it
    heads = (LAYER_BASE_HEAD, LAYER_OUTER_HEAD, LAYER_ITEM)
    for i in range(SIZE):
        for j in range(1, SIZE):
            if alpha[j - 1, i] and layer[j - 1, i] in heads and alpha[j, i] and layer[j, i] in (LAYER_BODY, LAYER_ARMOR):
                for jj in (j, j + 1):
                    if jj < SIZE and alpha[jj, i] and layer[jj, i] in (LAYER_BODY, LAYER_ARMOR):
                        out[jj, i] = ramps.step(rgb[jj, i] if face[jj, i] != FACE_SIDE else out[jj, i], -1)
    # outer head layer: 1 px shadow on the head below it, then 1 px proud of the silhouette
    sh = out.copy()
    for j in range(1, SIZE):
        for i in range(SIZE):
            if alpha[j, i] and layer[j, i] == LAYER_BASE_HEAD and alpha[j - 1, i] and layer[j - 1, i] == LAYER_OUTER_HEAD \
                    and face[j, i] == face[j - 1, i]:
                sh[j, i] = ramps.step(out[j, i], -1)
    out = sh
    grow = []
    for j in range(SIZE):
        for i in range(SIZE):
            if alpha[j, i]:
                continue
            for dj, di in ((1, 0), (0, 1), (0, -1), (-1, 0)):     # source below, right, left, above
                jj, ii = j + dj, i + di
                if 0 <= jj < SIZE and 0 <= ii < SIZE and alpha[jj, ii] and layer[jj, ii] == LAYER_OUTER_HEAD:
                    grow.append((j, i, tuple(out[jj, ii])))
                    break
    for j, i, c in grow:
        out[j, i] = c
        alpha[j, i] = True
        layer[j, i] = LAYER_OUTER_HEAD
    if post is not None:
        post(out, layer, face)
    # outline + backdrop
    ink = pal.rgb("ink.1")
    top, low = pal.rgb(bg[0]), pal.rgb(bg[1])
    img = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    for j in range(SIZE):
        for i in range(SIZE):
            if alpha[j, i]:
                img[j, i] = (*out[j, i], 255)
                continue
            edge = any(0 <= j + dj < SIZE and 0 <= i + di < SIZE and alpha[j + dj, i + di]
                       for dj, di in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            img[j, i] = (*(ink if edge else (top if j < BG_SPLIT else low)), 255)
    return Image.fromarray(img, "RGBA")


def covers_face(model) -> bool:
    """True if a head item model puts a face (north) in front of the eyes: a full helmet. The portrait then has no
    expressions to show (they would all be the same picture) and is framed with ``CAM_HELMET``."""
    disp = (model.get("display") or {}).get("head") or {}
    sc = 0.625 * float((disp.get("scale") or [1, 1, 1])[0])
    tr = [float(c) * 0.625 for c in (disp.get("translation") or [0, 0, 0])]
    for el in model.get("elements", []):
        if "north" not in (el.get("faces") or {}):
            continue
        f, t = el["from"], el["to"]
        xs = sorted(4 - ((q - 8) * sc + tr[0]) for q in (f[0], t[0]))
        ys = sorted(4 - ((q - 8) * sc + tr[1]) for q in (f[1], t[1]))
        z = 4 + (min(f[2], t[2]) - 8) * sc + tr[2]
        if xs[0] <= 2 and xs[1] >= 6 and ys[0] <= 4.0 and ys[1] >= 5.0 and z <= 0.5:
            return True
    return False


def framing(head_item) -> Cam:
    return CAM_HELMET if head_item is not None and covers_face(head_item[0]) else CAM


def npc_portrait(src: Sources, pal, nid: str, n: dict, skin_decl: dict, mood=None) -> Image.Image:
    rp = src.rp
    ramps = Ramps(pal)
    skin = Image.open(rp / "textures" / skin_decl["src"]).convert("RGBA")
    skin = lift_dark_face(finish_face(skin, portrait_id(nid, n), pal), ramps)
    slim = skin_decl.get("model") == "slim"
    head_model, chest_tex, head_tex = src.worn(n)
    head_item = src.head_model(head_model) if head_model else None
    cam = framing(head_item)
    rgb, alpha, layer, face = render_figure(skin, slim, cam, head_item, chest_tex, head_tex)
    bg = REGION_BG.get(str(skin_decl.get("region") or n.get("zone")), REGION_BG_DEFAULT)
    post = None
    if mood:
        f = Face(skin, ramps)

        def post(out, ly, fc):
            draw_mood(out, ly, fc, cam, f, mood, pal, ramps)
    return finish(rgb, alpha, layer, face, pal, bg, post)


def face_hidden(src: Sources, n: dict) -> bool:
    head_model, _, _ = src.worn(n)
    item = src.head_model(head_model) if head_model else None
    return item is not None and covers_face(item[0])


# ============================================================================================ non-NPC speakers

def _box_fill(a, uv, dims, c):
    """Every face of a skin box (uv = top-left of its net, dims = w, h, d) in one colour."""
    u, v = uv
    w, h, d = dims
    a[v:v + d, u + d:u + d + 2 * w] = c                 # top, bottom
    a[v + d:v + d + h, u:u + 2 * d + 2 * w] = c         # right, front, left, back


def deckhand_skin(pal) -> Image.Image:
    """The ferry boatswain (tutorial first dialog): forties, sun-browned, short beard, salt-stained navy knit cap,
    a rope coiled round the neck, half-closed unimpressed eyes. Painted as a 64x64 skin so the bust goes through
    the same projection, light and outline as every NPC portrait."""
    c = lambda ref: (*pal.rgb(ref), 255)
    a = np.zeros((64, 64, 4), dtype=np.uint8)
    sk, sh, dk = c("skin_c.2"), c("skin_c.1"), c("skin_c.0")
    hair, hair2, hair0 = c("hair_brown.1"), c("hair_brown.2"), c("hair_brown.0")
    coat, coat0, coat2 = c("dye_slate.1"), c("dye_slate.0"), c("dye_slate.2")
    rope1, rope2 = c("parch.1"), c("parch.2")
    cap, cap0, salt = c("dye_indigo.1"), c("dye_indigo.0"), c("dye_indigo.3")
    # head: skin all round, hair on the crown and the back
    _box_fill(a, (0, 0), (8, 8, 8), sk)
    a[0:8, 8:16] = hair
    a[8:16, 24:32] = hair
    # sides (right 0..8, left 16..24): ear, beard along the jaw, stubble towards the front
    for x0, front_at_high in ((0, True), (16, False)):
        side = a[8:16, x0:x0 + 8]
        side[0:3, :] = hair
        side[4, 3:5] = sh
        side[6:8, :] = hair
        f = 7 if front_at_high else 0
        side[5, f] = hair2
        side[5, 7 - f] = hair
        side[7, 7 - f] = hair0
    # face (front 8..16 x 8..16)
    f = a[8:16, 8:16]
    f[0:3, :] = hair
    f[3, :] = sk
    f[3, 1:3] = hair0                                   # low, straight brows
    f[3, 5:7] = hair0
    f[4, :] = sk
    f[4, 1], f[4, 2] = sh, c("hair_dark.0")             # heavy lid over a dark eye: half-closed
    f[4, 5], f[4, 6] = c("hair_dark.0"), sh
    f[4, 0] = f[4, 7] = sh
    f[5, :] = sk
    f[5, 4] = sh                                        # nose shadow
    f[5, 0] = f[5, 7] = sh
    f[6, :] = sk
    f[6, 0] = f[6, 7] = hair
    f[6, 1] = f[6, 6] = hair2                           # stubble along the jaw
    f[6, 3:5] = dk                                      # set mouth
    f[7, :] = hair
    f[7, 2] = f[7, 5] = hair2
    f[7, 0] = f[7, 7] = hair0
    # knit cap on the outer layer: crown + three rows down, vertical ribbing, a salt-stained cuff
    _box_fill(a, (32, 0), (8, 8, 8), (0, 0, 0, 0))
    a[0:8, 40:48] = cap
    a[3:5, 43:45] = cap0                                # gathered crown
    for x in range(32, 64):
        a[8:10, x] = cap0 if x % 2 == 0 else cap        # ribbing
        a[10, x] = cap                                  # folded cuff
    for (y, x) in ((10, 34), (10, 42), (9, 45), (10, 53), (10, 60)):
        a[y, x] = salt                                  # salt-bleached flecks
    # coat (body, both arms): slate oilskin, a darker placket
    _box_fill(a, (16, 16), (8, 12, 4), coat)
    _box_fill(a, (40, 16), (4, 12, 4), coat)
    _box_fill(a, (32, 48), (4, 12, 4), coat)
    a[20:32, 23] = coat0                                # placket
    a[20:32, 24] = coat2
    a[22, 21] = a[22, 26] = coat0
    a[16:20, 40:48] = coat2                             # arm tops catch the light
    a[48:52, 36:44] = coat2
    # rope coiled round the neck: two twisted turns on the chest, over the shoulders on the body top
    for y in (20, 21):
        for x in range(16, 40):
            a[y, x] = rope2 if (x + y) % 2 == 0 else rope1
    for x in range(20, 28):
        a[18, x] = rope2 if x % 2 == 0 else rope1
        a[19, x] = rope1 if x % 2 == 0 else rope2
    a[22, 23:25] = c("dye_linen.2")                     # a shirt collar under the coil
    return Image.fromarray(a, "RGBA")


# ============================================================================================ generic emblems

KIND_FIELD = {   # backdrop (upper, lower), emblem rim
    "merchant": ("gold.1", "gold.0"),
    "facility": ("mp.1", "mp.0"),
    "trainer": ("hp.1", "hp.0"),
    "rift": ("vio.1", "vio.0"),
    "guard": ("steel.1", "steel.0"),
    "resident": ("parch.1", "parch.0"),
}


def _disc(cx, cy, rx, ry, w=SIZE, h=SIZE):
    yy, xx = np.mgrid[0:h, 0:w]
    return ((xx + 0.5 - cx) / rx) ** 2 + ((yy + 0.5 - cy) / ry) ** 2 <= 1.0


def _rect(x0, y0, x1, y1, w=SIZE, h=SIZE):
    m = np.zeros((h, w), dtype=bool)
    m[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = True
    return m


def _poly(points, w=SIZE, h=SIZE):
    from PIL import ImageDraw
    im = Image.new("L", (w, h), 0)
    ImageDraw.Draw(im).polygon(points, fill=255)
    return np.asarray(im) > 0


def _shade(cv, mask, ramp, idx=(3, 2, 1, 0)):
    """Bevel-shade a solid region with a 4-step ramp: highlight, base, shade, deep."""
    tone = bevel_tones(mask)
    lut = {3: idx[0], 2: idx[1], 1: idx[2], 0: idx[3]}
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        cv.px(x, y, f"{ramp}.{lut[int(tone[y, x])]}")


def _outline(cv, mask, ref="ink.1"):
    h, w = mask.shape
    pad = np.pad(mask, 1)
    ring = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & ~mask
    ys, xs = np.nonzero(ring)
    for y, x in zip(ys, xs):
        cv.px(x, y, ref)


def _backdrop(cv, kind):
    top, low = KIND_FIELD[kind]
    cv.rect(0, 0, SIZE - 1, BG_SPLIT - 1, top)
    cv.rect(0, BG_SPLIT, SIZE - 1, SIZE - 1, low)


def _round_shade(cv, mask, tones, lx, ly, r):
    """Volume shading for a rounded body: tones[0] nearest the light point (lx, ly) ... tones[-1] farthest, the
    outermost ring on the lower right one step darker still (bevel)."""
    bt = bevel_tones(mask)
    ys, xs = np.nonzero(mask)
    n = len(tones)
    for y, x in zip(ys, xs):
        d = np.hypot(x + 0.5 - lx, y + 0.5 - ly) / r
        k = min(n - 1, int(d * (n - 1) + 0.35))
        if bt[y, x] <= 1:
            k = min(n - 1, k + 1)
        cv.px(x, y, tones[k])


def emblem_merchant(cv):
    """Coin pouch tied with a gold cord, a coin leaning on it."""
    body = _disc(23, 31, 12.5, 11) | _poly([(15, 22), (31, 22), (34, 28), (12, 28)])
    neck = _poly([(18, 16), (28, 16), (27, 22), (19, 22)])
    ruff = _poly([(14, 9), (18, 12), (23, 8), (28, 12), (32, 9), (30, 17), (16, 17)])
    coin = _disc(35.5, 36.5, 6, 6)
    sil = body | neck | ruff | coin
    _outline(cv, sil)
    _round_shade(cv, body, ["leather.3", "leather.3", "leather.2", "leather.2", "leather.1"], 17, 25, 16)
    for (x, y) in ((16, 25), (17, 25), (16, 26)):
        cv.px(x, y, "parch.3")
    _round_shade(cv, ruff, ["leather.3", "leather.2", "leather.1"], 17, 9, 13)
    ys, xs = np.nonzero(neck)
    for y, x in zip(ys, xs):
        cv.px(x, y, "leather.1" if x > 24 else "leather.2")
    # folds gathered under the cord
    for (x, y) in ((19, 23), (19, 24), (23, 23), (23, 24), (23, 25), (27, 23), (27, 24)):
        cv.px(x, y, "leather.1")
    # stitched seam along the bottom
    for x in range(14, 33, 3):
        y = max(yy for yy in range(48) if body[yy, x]) - 2
        cv.px(x, y, "leather.1")
    # gold cord: wrapped band, knot, two tails
    for x in range(17, 30):
        cv.px(x, 18, "gold.4" if x < 23 else "gold.3")
        cv.px(x, 19, "gold.2" if x < 23 else "gold.1")
    _outline(cv, _rect(17, 18, 29, 19) & ~(ruff | neck | body), "ink.1")
    knot = _disc(22.5, 19.5, 2, 2)
    _shade(cv, knot, "gold", (5, 4, 2, 1))
    for (x, y, c) in ((21, 21, "gold.4"), (20, 22, "gold.3"), (20, 23, "gold.3"), (19, 24, "gold.2"),
                      (24, 21, "gold.3"), (25, 22, "gold.3"), (25, 23, "gold.2"), (26, 24, "gold.2")):
        cv.px(x, y, c)
    # coin: rim, face, embossed lozenge
    _shade(cv, coin, "gold", (5, 4, 2, 1))
    face = _disc(35.5, 36.5, 4, 4)
    ys, xs = np.nonzero(face)
    for y, x in zip(ys, xs):
        cv.px(x, y, "gold.3" if x + y < 72 else "gold.2")
    loz = _poly([(35.5, 33), (38, 36.5), (35.5, 40), (33, 36.5)])
    ys, xs = np.nonzero(loz)
    for y, x in zip(ys, xs):
        cv.px(x, y, "gold.5" if x + y < 72 else "gold.4")


def emblem_facility(cv):
    """Lit lantern on a ring: the keepers' sign (guide icon)."""
    ring = _disc(24, 7, 3.5, 3.5) & ~_disc(24, 7, 1.6, 1.6)
    cap = _poly([(16, 15), (24, 10), (32, 15)]) | _rect(15, 15, 32, 16)
    glass = _rect(17, 17, 30, 34)
    base = _rect(15, 35, 32, 37) | _rect(18, 38, 29, 39)
    bars = _rect(17, 17, 18, 34) | _rect(29, 17, 30, 34) | _rect(23, 17, 24, 34)
    sil = ring | cap | glass | base
    _outline(cv, sil)
    _shade(cv, ring, "gold", (4, 3, 2, 1))
    _shade(cv, cap, "gold", (4, 3, 2, 1))
    _shade(cv, base, "gold", (4, 3, 2, 1))
    # glass: warm light, brightest round the flame, dimmer at the edges
    for y in range(17, 35):
        for x in range(17, 31):
            d = ((x + 0.5 - 24) / 6.5) ** 2 + ((y + 0.5 - 27) / 8) ** 2
            cv.px(x, y, "parch.5" if d < 0.18 else "lightning.2" if d < 0.45 else "lightning.1" if d < 0.85 else "gold.3")
    flame = _poly([(24, 21), (27, 28), (24, 31), (21, 28)])
    ys, xs = np.nonzero(flame)
    for y, x in zip(ys, xs):
        cv.px(x, y, "parch.5" if y > 25 else "lightning.2")
    cv.px(24, 29, "holy.2")
    bt = bevel_tones(bars)
    ys, xs = np.nonzero(bars)
    for y, x in zip(ys, xs):
        cv.px(x, y, "gold.4" if bt[y, x] >= 3 else "gold.2" if bt[y, x] >= 2 else "gold.1")
    cv.hline(19, 28, 17, "gold.1")


def emblem_trainer(cv):
    """Training dummy on a post: straw head, cross-bar arms, red target on the chest."""
    post = _rect(22, 30, 25, 42)
    foot = _rect(17, 41, 30, 43)
    arms = _rect(9, 22, 38, 25)
    body = _poly([(17, 19), (31, 19), (29, 34), (19, 34)])
    head = _disc(24, 12.5, 5.5, 6)
    sil = post | foot | arms | body | head
    _outline(cv, sil)
    _shade(cv, post, "wood", (3, 2, 1, 0))
    _shade(cv, foot, "wood", (3, 2, 1, 0))
    _shade(cv, arms, "wood", (3, 2, 1, 0))
    _shade(cv, body, "parch", (4, 3, 2, 1))
    _shade(cv, head, "parch", (4, 3, 2, 1))
    # straw binding: twine bands
    for x in range(17, 32):
        if body[21, x]:
            cv.px(x, 21, "leather.1")
        if body[32, x]:
            cv.px(x, 32, "leather.1")
    for x in range(19, 30):
        if head[17, x]:
            cv.px(x, 17, "leather.1")
    # straw strands on the arms' ends
    for (x, y) in ((8, 21), (8, 26), (39, 21), (39, 26)):
        cv.px(x, y, "parch.3")
    # target
    t1 = _disc(24, 27, 4.5, 4.5)
    t2 = _disc(24, 27, 2.6, 2.6)
    for m, c in ((t1, "hp.2"), (t2, "parch.5")):
        ys, xs = np.nonzero(m)
        for y, x in zip(ys, xs):
            cv.px(x, y, c)
    for (x, y) in ((24, 27), (23, 27), (24, 26), (23, 26)):
        cv.px(x, y, "hp.1")


def emblem_rift(cv):
    """A violet tear with a pale core, edges ragged."""
    pts = [(24, 4), (27, 11), (31, 15), (29, 21), (33, 27), (28, 33), (27, 40), (24, 44), (21, 40), (19, 33),
           (15, 27), (19, 21), (17, 15), (21, 11)]
    tear = _poly(pts)
    _outline(cv, tear)
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    ys, xs = np.nonzero(tear)
    for y, x in zip(ys, xs):
        d = abs(x + 0.5 - 24) / (1.0 + 7.5 * np.sin(np.pi * min(1.0, max(0.0, (y - 4) / 40.0))))
        c = "vio.5" if d < 0.18 else "vio.4" if d < 0.42 else "vio.3" if d < 0.7 else "vio.2"
        cv.px(x, y, c)
    core = _poly([(24, 12), (25, 24), (24, 36), (23, 24)])
    ys, xs = np.nonzero(core)
    for y, x in zip(ys, xs):
        cv.px(x, y, "vio.5")
    for (x, y) in ((24, 22), (24, 23), (24, 24), (24, 25)):
        cv.px(x, y, "parch.5")
    # loose shards
    for (x, y, c) in ((12, 13, "vio.4"), (11, 14, "vio.3"), (36, 33, "vio.4"), (37, 34, "vio.3"), (34, 10, "vio.3"),
                      (13, 36, "vio.3")):
        cv.px(x, y, c)


def emblem_guard(cv):
    """Steel heater shield with a gold boss, spear upright behind it."""
    shaft = _rect(33, 8, 34, 43)
    head = _poly([(33.5, 1), (37, 7), (33.5, 10), (30, 7)])
    shield = _poly([(9, 12), (31, 12), (31, 25), (20, 40), (9, 25)])
    sil = shaft | head | shield
    _outline(cv, sil)
    _shade(cv, shaft, "wood", (3, 2, 1, 0))
    _shade(cv, head, "steel", (3, 2, 1, 0))
    _shade(cv, shield, "steel", (3, 2, 1, 0))
    inner = _poly([(12, 15), (28, 15), (28, 25), (20, 36), (12, 25)])
    ys, xs = np.nonzero(inner)
    for y, x in zip(ys, xs):
        cv.px(x, y, "steel.2" if x + y < 40 else "steel.1")
    for y in range(15, 37):            # cross band
        if inner[y, 20]:
            cv.px(19, y, "mp.1")
            cv.px(20, y, "mp.1")
            cv.px(21, y, "mp.0")
    for x in range(12, 29):
        if inner[21, x]:
            cv.px(x, 20, "mp.1")
            cv.px(x, 21, "mp.1")
            cv.px(x, 22, "mp.0")
    boss = _disc(20.5, 21.5, 3.2, 3.2)
    _shade(cv, boss, "gold", (5, 4, 2, 1))
    cv.px(19, 20, "gold.5")


def emblem_resident(cv):
    """Cottage: thatched roof, warm window, plank door."""
    roof = _poly([(7, 22), (24, 7), (41, 22), (38, 24), (10, 24)])
    wall = _rect(11, 24, 36, 41)
    chim = _rect(30, 9, 33, 16)
    sil = roof | wall | chim
    _outline(cv, sil)
    _shade(cv, chim, "ash", (4, 3, 2, 1))
    _shade(cv, wall, "parch", (4, 3, 2, 1))
    _shade(cv, roof, "gold", (3, 2, 1, 0))
    for y in range(10, 24, 3):           # thatch rows
        for x in range(8, 41):
            if roof[y, x] and roof[y - 1, x]:
                cv.px(x, y, "gold.1")
    cv.hline(10, 37, 24, "leather.1")
    door = _rect(16, 31, 21, 41)
    ys, xs = np.nonzero(door)
    for y, x in zip(ys, xs):
        cv.px(x, y, "wood.2" if x in (16, 19) else "wood.1")
    cv.px(20, 36, "gold.4")
    win = _rect(26, 29, 32, 35)
    ys, xs = np.nonzero(win)
    for y, x in zip(ys, xs):
        cv.px(x, y, "lightning.1" if (x + y) % 7 else "parch.5")
    cv.vline(29, 29, 35, "wood.1")
    cv.hline(26, 32, 32, "wood.1")
    _outline(cv, win, "wood.0")


EMBLEMS = {"merchant": emblem_merchant, "facility": emblem_facility, "trainer": emblem_trainer, "rift": emblem_rift,
           "guard": emblem_guard, "resident": emblem_resident}


def generic(pal, kind) -> Image.Image:
    cv = Canvas(SIZE, SIZE, pal)
    _backdrop(cv, kind)
    EMBLEMS[kind](cv)
    return cv.image()


def narrator(pal) -> Image.Image:
    """Bell of Resona inside a gold ring, two cyan resonance arcs either side, on ink.3."""
    cv = Canvas(SIZE, SIZE, pal)
    cv.rect(0, 0, SIZE - 1, SIZE - 1, "ink.3")
    cv.rect(0, BG_SPLIT, SIZE - 1, SIZE - 1, "ink.2")
    ring = _disc(24, 24, 19.5, 19.5) & ~_disc(24, 24, 16.5, 16.5)
    _outline(cv, ring)
    tone = bevel_tones(ring)
    ys, xs = np.nonzero(ring)
    for y, x in zip(ys, xs):
        t = int(tone[y, x])
        cv.px(x, y, "gold.4" if (x + y < 46 and t >= 2) else "gold.3" if t >= 2 else "gold.2")
    inner = _disc(24, 24, 16.5, 16.5)
    ys, xs = np.nonzero(inner)
    for y, x in zip(ys, xs):
        cv.px(x, y, "ink.2" if y >= 24 else "ink.3")
    # arcs (two per side), cyan.4 outer / cyan.3 inner
    yy, xx = np.mgrid[0:SIZE, 0:SIZE]
    for r, c in ((14.2, "cyan.4"), (11.6, "cyan.3")):
        d = np.hypot(xx + 0.5 - 24, yy + 0.5 - 23)
        arc = (np.abs(d - r) < 0.6) & (np.abs(yy + 0.5 - 23) < r * 0.55) & (np.abs(xx + 0.5 - 24) > 7)
        ys, xs = np.nonzero(arc)
        for y, x in zip(ys, xs):
            cv.px(x, y, c)
    # bell: crown loop, shoulders, waist, flared mouth, clapper
    bell = (_poly([(20, 15), (28, 15), (30, 24), (33, 31), (15, 31), (18, 24)]) | _rect(14, 31, 33, 32)
            | _disc(24, 13.5, 2.4, 2.2))
    _outline(cv, bell)
    _shade(cv, bell, "gold", (4, 3, 2, 1))
    cv.hline(16, 31, 29, "gold.2")
    cv.hline(17, 30, 28, "gold.4")
    cv.px(24, 13, "ink.1")
    clap = _disc(24, 34.5, 1.8, 1.8)
    _outline(cv, clap)
    _shade(cv, clap, "gold", (4, 3, 2, 1))
    # the crack (the first toll)
    for (x, y) in ((25, 17), (25, 18), (24, 19), (24, 20), (25, 21)):
        cv.px(x, y, "gold.1")
    return cv.image()


# ============================================================================================ build step

def _override(rp: Path, gid_tail: str):
    """resourcepack/textures/portrait/<id>.png or <id>.<mood>.png (hand-finished)."""
    name = gid_tail.replace("/", ".") + ".png"
    p = rp / "textures" / "portrait" / name
    return (f"portrait/{name}", p) if p.exists() else (None, None)


def build_images(ctx, wanted=None) -> dict:
    """gen id -> image for every portrait gen id declared in portraits.yml (or ``wanted``)."""
    rp = ctx.rp
    if wanted is None:
        decl = rp / DECL
        if not decl.exists():
            return {}
        with open(decl, encoding="utf-8") as f:
            data = yaml.safe_load(f) or {}
        wanted = [str((g or {}).get("gen")) for g in (data.get("glyphs") or {}).values() if (g or {}).get("gen")]
    pal = ctx.palette
    src = Sources(ctx)
    npcs = load_npcs(ctx.root)
    skins = load_skins(rp)
    by_portrait = {}
    for nid, n in npcs.items():
        by_portrait.setdefault(portrait_id(nid, n), nid)
    out = {}
    for gid in wanted:
        if not gid.startswith("portrait/"):
            continue
        tail = gid[len("portrait/"):]
        rel, path = _override(rp, tail)
        if path is not None:
            img = Image.open(path).convert("RGBA")
            if img.size != (SIZE, SIZE):
                ctx.error(f"resourcepack/textures/{rel}: portraits are {SIZE}x{SIZE}, got {img.width}x{img.height}")
                continue
            ctx.used_textures.add(rel)
            out[gid] = img
            continue
        if tail == "narrator":
            out[gid] = narrator(pal)
            continue
        if tail.startswith("generic_"):
            kind = tail[len("generic_"):]
            if kind not in EMBLEMS:
                ctx.error(f"{DECL}: unknown kind '{kind}' in {gid}")
                continue
            out[gid] = generic(pal, kind)
            continue
        if tail in SPEAKERS_EXTRA:
            painter, region = SPEAKERS_EXTRA[tail]
            skin = globals()[painter](pal)
            rgb, alpha, layer, face = render_figure(skin, False, CAM)
            out[gid] = finish(rgb, alpha, layer, face, pal, REGION_BG.get(region, REGION_BG_DEFAULT))
            continue
        pid, _, mood = tail.partition("/")
        nid = by_portrait.get(pid)
        if nid is None:
            ctx.error(f"{DECL}: {gid}: no NPC in content/npcs uses portrait '{pid}'")
            continue
        if mood and mood not in MOODS:
            ctx.error(f"{DECL}: {gid}: unknown mood '{mood}' ({', '.join(MOODS)})")
            continue
        sd = skins.get(nid)
        if sd is None:
            ctx.error(f"{DECL}: {gid}: NPC '{nid}' has no skin in npc_skins.yml and no hand-finished portrait")
            continue
        out[gid] = npc_portrait(src, pal, nid, npcs[nid], sd, mood or None)
    # an expression that draws the same picture as the default face is a wasted glyph (and a test that counts moods
    # would count it): a face the outer layer or a head item covers gets no moods (expected_glyphs)
    for gid, img in out.items():
        base, _, mood = gid[len("portrait/"):].partition("/")
        ref = out.get(f"portrait/{base}")
        if mood and ref is not None and np.array_equal(np.asarray(img), np.asarray(ref)):
            ctx.warn(f"{DECL}: {gid} draws the same picture as portrait/{base} (the face is covered)")
    return out


def generate(ctx):
    imgs = build_images(ctx)
    for gid, img in imgs.items():
        if img.width > 256 or img.height > 256:
            raise ValueError(f"{gid} is {img.width}x{img.height}: the client drops glyphs larger than 256 px")
        ctx.gen_images[gid] = img
    try:
        from check_portraits import check
    except ImportError:            # running outside tools/pack on sys.path
        sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
        from check_portraits import check
    check(ctx)


# ============================================================================================ preview

def _frame_and_portrait(pal, img):
    """Portrait inside the dialogue frame, as the screen draws it (frame at -60, portrait at -56, top 19 / 23)."""
    from .screens import portrait_frame
    fr = portrait_frame(pal)
    out = Image.new("RGBA", fr.size, (0, 0, 0, 0))
    out.alpha_composite(fr)
    out.alpha_composite(img, (4, 4))
    return out


def preview(root: Path, out_dir: Path):
    sys.path.insert(0, str(root / "tools" / "pack"))
    from rpack.ctx import BuildContext
    from rpack.palette import Palette
    from rpack.mock import McFont
    import preview_skins as ps

    ctx = BuildContext(root=root)
    ctx.palette = Palette(root / "resourcepack" / "palette.yml")
    pal = ctx.palette
    glyphs, info = expected_glyphs(root)
    imgs = build_images(ctx, [g for _, g in glyphs])
    font = McFont()

    def label(text, color=(237, 230, 214), k=2):
        w = max(1, font.width(text) + 1)
        im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
        font.draw(im, 0, 0, text, color)
        return im.resize((im.width * k, im.height * k), Image.NEAREST)

    sources, get = ps.load_sources()
    npcs = info["npcs"]
    S = 3                                             # GUI scale shown
    rows = []
    bgc = (40, 38, 44, 255)
    for nid in info["talk"]:
        pid = portrait_id(nid, npcs[nid])
        gid = f"portrait/{pid}"
        if gid not in imgs:
            continue
        cells = []
        # in-world reference: the mannequin at 3/4 front (preview_skins renderer)
        if nid in sources:
            img, d = sources[nid]
            q = ps.all_quads(nid, img, d, get)
            fig = ps.figure(q, -35, 10, 4, (112, 112, 118, 255), w=18, h=42)
            cells.append(fig.crop((0, 0, fig.width, fig.height // 2 + 20)))
        fp = _frame_and_portrait(pal, imgs[gid])
        cells.append(fp.resize((fp.width * S, fp.height * S), Image.NEAREST))
        for m in MOODS:
            g = f"{gid}/{m}"
            if g in imgs:
                cells.append(imgs[g].resize((SIZE * 2, SIZE * 2), Image.NEAREST))
        cells.append(imgs[gid].resize((SIZE, SIZE), Image.NEAREST))      # GUI scale 1
        lab = label(f"{nid}  ({kind_of(npcs[nid])})")
        hgt = max(c.height for c in cells) + lab.height + 10
        wid = sum(c.width for c in cells) + 8 * (len(cells) + 1)
        row = Image.new("RGBA", (wid, hgt), bgc)
        row.alpha_composite(lab, (6, 2))
        x = 8
        for c in cells:
            row.alpha_composite(c, (x, lab.height + 6))
            x += c.width + 8
        rows.append(row)
    # generics + narrator
    gen_cells = []
    for k in KINDS + ["narrator"]:
        g = f"portrait/{'generic_' + k if k != 'narrator' else 'narrator'}"
        fp = _frame_and_portrait(pal, imgs[g])
        cell = Image.new("RGBA", (fp.width * S + 8, fp.height * S + 26), bgc)
        cell.alpha_composite(label(k), (4, 2))
        cell.alpha_composite(fp.resize((fp.width * S, fp.height * S), Image.NEAREST), (4, 24))
        gen_cells.append(cell)
    gen_row = Image.new("RGBA", (sum(c.width for c in gen_cells) + 8 * (len(gen_cells) + 1),
                                 max(c.height for c in gen_cells) + 8), bgc)
    x = 8
    for c in gen_cells:
        gen_row.alpha_composite(c, (x, 4))
        x += c.width + 8
    rows.append(gen_row)
    # two columns of NPC rows
    half = (len(rows) - 1 + 1) // 2
    cols = [rows[:half], rows[half:-1]]
    colw = [max(r.width for r in c) for c in cols]
    colh = [sum(r.height + 6 for r in c) for c in cols]
    W = max(sum(colw) + 24, gen_row.width + 16)
    H = max(colh) + gen_row.height + 60
    sheet = Image.new("RGBA", (W, H), (24, 22, 26, 255))
    sheet.alpha_composite(label("NPC dialogue portraits: world (3/4), frame x3, moods x2 (smile worry angry surprise), x1",
                                (242, 196, 109)), (8, 6))
    x = 8
    for c, w in zip(cols, colw):
        y = 34
        for r in c:
            sheet.alpha_composite(r, (x, y))
            y += r.height + 6
        x += w + 8
    sheet.alpha_composite(gen_row, (8, max(colh) + 44))
    out_dir.mkdir(parents=True, exist_ok=True)
    sheet.save(out_dir / "npc_portraits.png")
    det = out_dir / "npc_portraits"
    det.mkdir(exist_ok=True)
    for gid, img in imgs.items():
        img.resize((SIZE * 8, SIZE * 8), Image.NEAREST).save(det / (gid[len("portrait/"):].replace("/", ".") + ".png"))
    return sheet.size, len(imgs)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--write-decl", action="store_true", help="rewrite resourcepack/glyphs/portraits.yml")
    ap.add_argument("--preview", action="store_true", help="write resourcepack/build/previews/npc_portraits.png")
    args = ap.parse_args(argv)
    root = Path(__file__).resolve().parents[3]
    if args.write_decl:
        print(f"portraits.yml: {write_decl(root)} glyphs")
    if args.preview:
        size, n = preview(root, root / "resourcepack" / "build" / "previews")
        print(f"npc_portraits.png {size[0]}x{size[1]}, {n} portraits")
    if not (args.write_decl or args.preview):
        ap.print_help()
    return 0


if __name__ == "__main__":
    sys.exit(main())
