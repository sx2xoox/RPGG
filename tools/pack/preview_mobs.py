#!/usr/bin/env python3
"""Composite preview of every mob as the game assembles it (docs/modules/mob_remake.md).

    python3 tools/pack/preview_mobs.py                 # all 99 mobs, contact sheets per region
    python3 tools/pack/preview_mobs.py cog_hound ...   # only these ids (one sheet: picked.png)
    python3 tools/pack/preview_mobs.py --cell 420 rust_golem   # bigger cells for a close look

Unlike the per-model sheets the generators write (resourcepack/build/previews/mob_bodies/, rig model alone), this
reads each mob's ``body:`` section from plugin/src/main/resources/content/mobs/*.yml and places EVERY part - rig,
capes, quivers, ``neck`` heads - with the same math as the plugin (gg.resona.mob.body.BodyMath.transform / neck):

    item display transform NONE: model centre (8, 8, 8) on the part point, 16 units = 1 block x part scale
    part point  = at[right, height, forward] x base scale     (base scale = ``scale:`` attribute x slime ``size``)
    part scale  = scale x base scale
    model axes  = +x body right, +y up, -z body forward        (models face -Z, docs/modules/mob_bodies.md §2.4)

Neck parts are drawn at rest (head yaw = body yaw, pitch 0), where BodyMath.neck equals BodyMath.transform. A part
whose model is not an item definition in resourcepack/items/*.yml is skipped in game (BodyRigs.attach) - the sheet
prints it in red instead of drawing it. Cells per mob: rest 3/4 front, rest side, rest front, attack 3/4 front,
attack side, each with a 2-block player silhouette at the same scale on the left.

Output: resourcepack/build/previews/mob_triage/<nn>_<region>[_k].png
"""
from __future__ import annotations

import json
import math
import re
import sys
from functools import lru_cache
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RP = ROOT / "resourcepack"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"
OUT = RP / "build" / "previews" / "mob_triage"
sys.path.insert(0, str(Path(__file__).resolve().parent))

REGIONS = [("fields", "속삭이는 들판"), ("rustwood", "녹슨 숲"), ("dunes", "유리 사구"), ("tundra", "침묵의 설원"),
           ("mire", "잿빛 늪"), ("deep", "공허 심연"), ("belfry", "무너진 종탑"), ("world_boss", "월드 보스")]
REGION_BY_NAME = {"속삭이는 들판": "fields", "녹슨 숲": "rustwood", "유리 사구": "dunes", "숨죽인 설원": "tundra",
                  "침묵의 설원": "tundra", "잿빛 늪": "mire", "텅 빈 심층": "deep", "공허 심연": "deep",
                  "무너진 종탑": "belfry"}
FILE_REGION = {"01": "fields", "02": "rustwood", "03": "dunes", "04": "tundra", "05": "mire", "06": "deep",
               "07": "belfry", "08": "world_boss"}

FACE_CORNERS = {  # tl, tr, br, bl in element unit cube (uv u0v0, u1v0, u1v1, u0v1)
    "north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
    "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)],
}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
           "down": (0, -1, 0)}

BG = (34, 31, 33)


# ------------------------------------------------------------------------------------------------ content
def load_mobs():
    """[(id, def, region)] in file order."""
    out = []
    for f in sorted(MOBS.glob("*.yml")):
        text = f.read_text(encoding="utf-8")
        data = yaml.safe_load(text) or {}
        region = FILE_REGION.get(f.name[:2])
        # variants / rares: the region is the last section comment above the id
        current = None
        reg_of = {}
        for line in text.splitlines():
            m = re.match(r"#\s*-*\s*(\S.*?)\s*$", line)
            if m and m.group(1) in REGION_BY_NAME:
                current = REGION_BY_NAME[m.group(1)]
            m = re.match(r"^([a-z0-9_]+):\s*$", line)
            if m:
                reg_of[m.group(1)] = current
        for mid, d in data.items():
            if not isinstance(d, dict) or "body" not in d:
                continue
            out.append((mid, d, region or reg_of.get(mid) or "world_boss", f.name))
    return out


@lru_cache(maxsize=None)
def item_definitions():
    ids = set()
    for f in (RP / "items").glob("*.yml"):
        doc = yaml.safe_load(f.read_text(encoding="utf-8")) or {}
        ids.update((doc.get("items") or {}).keys())
    return ids


@lru_cache(maxsize=None)
def load_model(mid):
    p = RP / "models" / f"{mid}.json"
    if not p.exists():
        return None
    doc = json.loads(p.read_text(encoding="utf-8"))
    texs = {}
    for k, ref in (doc.get("textures") or {}).items():
        if k == "particle":
            continue
        path = ref.split(":", 1)[-1]
        tp = RP / "textures" / f"{path}.png"
        sp = RP / "sprites" / f"{path}.yml"
        if tp.exists():
            texs[k] = Image.open(tp).convert("RGBA")
        elif sp.exists():  # palette sprite, painted by build.py
            from rpack.palette import Palette
            from rpack.sprite import parse_sprite
            texs[k] = parse_sprite(sp, Palette(RP / "palette.yml"))[0].convert("RGBA")
        else:
            print(f"warning: no texture {ref} for {mid}", file=sys.stderr)
    return doc, texs


def base_scale(d):
    s = float(d.get("scale", 1) or 1)
    if d.get("entity") in ("slime", "magma_cube"):
        s *= float(d.get("size", 1) or 1)
    return s


def parts_of(d):
    body = d.get("body") or {}
    out = []
    for p in body.get("parts") or []:
        at = p.get("at", [0, 0, 0])
        out.append({"model": p["model"], "at": [float(v) for v in at], "scale": float(p.get("scale", 1)),
                    "walk": p.get("walk") or [], "attack": p.get("attack"), "neck": p.get("neck")})
    return out


# ------------------------------------------------------------------------------------------------ geometry
def rot_matrix(axis, ang):
    a = math.radians(ang)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def part_faces(model_id, at, k):
    """World faces (body space R, U, F) of one part: [(corners 4x3, normal, tex, uv, rot)]."""
    m = load_model(model_id)
    if m is None:
        return None
    doc, texs = m
    faces = []
    for el in doc.get("elements", []):
        f, t = np.array(el["from"], float), np.array(el["to"], float)
        R, o = np.eye(3), np.zeros(3)
        r = el.get("rotation")
        if r:
            R = (rot_matrix(r["axis"], r["angle"]) if "axis" in r else rot_matrix("z", r.get("z", 0))
                 @ rot_matrix("y", r.get("y", 0)) @ rot_matrix("x", r.get("x", 0)))
            if r.get("rescale"):
                sc = 1 / math.cos(math.radians(abs(r["angle"])))
                S = np.diag([1 if r["axis"] == "x" else sc, 1 if r["axis"] == "y" else sc,
                             1 if r["axis"] == "z" else sc])
                R = R @ S
            o = np.array(r["origin"], float)
        for dname, fc in el.get("faces", {}).items():
            tex = texs.get(fc.get("texture", "#0").lstrip("#"))
            if tex is None:
                continue
            cs = np.array([R @ ((f + (t - f) * np.array(cc, float)) - o) + o for cc in FACE_CORNERS[dname]])
            n = R @ np.array(NORMALS[dname], float)
            # model -> body: right = x-8, up = y-8, forward = -(z-8); 16 units = 1 block x k
            W = np.stack([(cs[:, 0] - 8), (cs[:, 1] - 8), -(cs[:, 2] - 8)], axis=1) * (k / 16) + np.array(at)
            nw = np.array([n[0], n[1], -n[2]])
            uv = fc.get("uv") or [0, 0, 16, 16]
            faces.append((W, nw, tex, uv, int(fc.get("rotation", 0)), bool(el.get("light_emission"))))
    return faces


def assemble(d, attack=False, pick=None):
    """All faces of the mob in body space, plus the list of skipped (missing) models. ``pick(part)`` names a frame."""
    s = base_scale(d)
    faces, missing = [], []
    defs = item_definitions()
    for p in parts_of(d):
        mid = p["attack"] if attack and p["attack"] else p["model"]
        if attack and p["attack"] and p["attack"] not in defs:
            mid = p["model"]  # BodyRigs falls back to the rest model
        if pick:
            want = pick(p)
            mid = want if want and (RP / "models" / f"{want}.json").exists() else p["model"]
        if p["model"] not in defs:
            missing.append(p["model"])
            continue
        at = [p["at"][0] * s, p["at"][1] * s, p["at"][2] * s]
        fs = part_faces(mid, at, p["scale"] * s)
        if fs is None:
            missing.append(mid)
            continue
        faces += fs
    return faces, missing


def camera(theta, phi):
    t, ph = math.radians(theta), math.radians(phi)
    c = np.array([math.sin(t) * math.cos(ph), math.sin(ph), math.cos(t) * math.cos(ph)])
    right = np.array([-math.cos(t), 0, math.sin(t)])
    up = np.array([-math.sin(t) * math.sin(ph), math.cos(ph), -math.cos(t) * math.sin(ph)])
    return right, up, c


def light(n):
    n = n / (np.linalg.norm(n) + 1e-9)
    up = 1.0 if n[1] > 0 else 0.5
    return n[1] ** 2 * up + n[2] ** 2 * 0.8 + n[0] ** 2 * 0.62


def raster(faces, view, ppb, size, origin, img=None, zbuf=None, flat=None, trans=None):
    """Z-buffered orthographic raster. origin: screen px of body point (0, 0, 0)."""
    Wd, Hd = size
    if img is None:
        img = np.zeros((Hd, Wd, 4), np.uint8)
        img[..., :3] = BG
        img[..., 3] = 255
    if zbuf is None:
        zbuf = np.full((Hd, Wd), -1e9)
    right, up, c = camera(*view)
    for W, n, tex, uv, rot, glow in faces:
        if np.dot(n, c) <= 1e-6:
            continue
        sx = W @ right * ppb + origin[0]
        sy = -(W @ up) * ppb + origin[1]
        sz = W @ c
        x0, y0 = sx[0], sy[0]
        ax, ay, bx, by = sx[1] - x0, sy[1] - y0, sx[3] - x0, sy[3] - y0
        det = ax * by - ay * bx
        if abs(det) < 1e-6:
            continue
        minx, maxx = int(max(0, math.floor(sx.min()))), int(min(Wd - 1, math.ceil(sx.max())))
        miny, maxy = int(max(0, math.floor(sy.min()))), int(min(Hd - 1, math.ceil(sy.max())))
        if minx > maxx or miny > maxy:
            continue
        ys, xs = np.mgrid[miny:maxy + 1, minx:maxx + 1]
        px, py = xs + 0.5 - x0, ys + 0.5 - y0
        a = (px * by - py * bx) / det
        b = (ax * py - ay * px) / det
        inside = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
        if not inside.any():
            continue
        z = sz[0] + a * (sz[1] - sz[0]) + b * (sz[3] - sz[0])
        if flat is not None:
            col = np.zeros(a.shape + (4,), np.uint8)
            col[..., :3] = flat
            col[..., 3] = 255
        else:
            u0, v0, u1, v1 = uv
            for _ in range((rot // 90) % 4):  # face uv rotation (clockwise): rotate sampling coords
                a, b = b, 1 - a
            tw, th = tex.size
            u = (u0 + a * (u1 - u0)) * tw / 16
            v = (v0 + b * (v1 - v0)) * th / 16
            ui = np.clip(np.floor(u).astype(int), 0, tw - 1)
            vi = np.clip(np.floor(v).astype(int), 0, th - 1)
            arr = np.asarray(tex)
            col = arr[vi, ui].copy()
            lf = 1.0 if glow else light(n)
            col[..., :3] = np.clip(col[..., :3] * lf, 0, 255).astype(np.uint8)
        ok = inside & (col[..., 3] == 255) & (z > zbuf[miny:maxy + 1, minx:maxx + 1])
        sub = img[miny:maxy + 1, minx:maxx + 1]
        sub[ok] = col[ok]
        zbuf[miny:maxy + 1, minx:maxx + 1][ok] = z[ok]
        if trans is not None:  # translucent texels (ooze shells): blended back to front after the opaque pass
            tm = inside & (col[..., 3] > 0) & (col[..., 3] < 255)
            if tm.any():
                trans.append((ys[tm], xs[tm], z[tm], col[tm]))
    return img, zbuf


def blend(img, zbuf, trans):
    if not trans:
        return
    ys = np.concatenate([t[0] for t in trans])
    xs = np.concatenate([t[1] for t in trans])
    zs = np.concatenate([t[2] for t in trans])
    cs = np.concatenate([t[3] for t in trans]).astype(float)
    keep = zs > zbuf[ys, xs]
    order = np.argsort(zs[keep])
    ys, xs, cs = ys[keep][order], xs[keep][order], cs[keep][order]
    for y, x, c in zip(ys, xs, cs):
        a = c[3] / 255
        img[y, x, :3] = (img[y, x, :3] * (1 - a) + c[:3] * a).astype(np.uint8)


def box_faces(lo, hi):
    lo, hi = np.array(lo, float), np.array(hi, float)
    out = []
    for dname, cs in FACE_CORNERS.items():
        P = np.array([lo + (hi - lo) * np.array(cc, float) for cc in cs])
        # body space here is already (R, U, F) with F = +z of the unit cube flipped like models
        P[:, 2] = -P[:, 2]
        n = np.array(NORMALS[dname], float)
        n[2] = -n[2]
        out.append((P, n, None, None, 0, False))
    return out


def player_faces(right_offset):
    """2-block reference figure (head 0.5, body 0.75, legs 0.75), placed at body-space right = right_offset."""
    r = right_offset
    boxes = [((r - 0.25, 1.5, -0.25), (r + 0.25, 2.0, 0.25)),
             ((r - 0.25, 0.75, -0.125), (r + 0.25, 1.5, 0.125)),
             ((r - 0.5, 0.75, -0.125), (r - 0.25, 1.5, 0.125)),
             ((r + 0.25, 0.75, -0.125), (r + 0.5, 1.5, 0.125)),
             ((r - 0.25, 0.0, -0.125), (r + 0.25, 0.75, 0.125))]
    fs = []
    for lo, hi in boxes:
        # box_faces flips z; pass -z bounds so the box stays centred
        fs += box_faces((lo[0], lo[1], -hi[2]), (hi[0], hi[1], -lo[2]))
    return fs


def extent(faces):
    if not faces:
        return np.zeros(3), np.zeros(3)
    pts = np.concatenate([f[0] for f in faces])
    return pts.min(axis=0), pts.max(axis=0)


VIEWS = [("3/4", (35, 18)), ("side", (90, 0)), ("front", (0, 6)), ("atk 3/4", (35, 18)), ("atk side", (90, 0))]


def render_mob(d, cell=(250, 250)):
    rest, missing = assemble(d, False)
    atk, _ = assemble(d, True)
    lo, hi = extent(rest + atk)
    half = max(abs(lo[0]), abs(hi[0]), abs(lo[2]), abs(hi[2]), 0.3)
    # one scale for all cells of the mob: fit mob + player in every view
    ppb = 90.0
    plans = []
    for name, view in VIEWS:
        right, up, c = camera(*view)
        faces = atk if name.startswith("atk") else rest
        pr = -right * (half + 0.9)
        pf = [(P + pr, n, None, None, 0, False) for P, n, *_ in player_faces(0)]
        pts = np.concatenate([f[0] for f in faces + pf])
        sx, sy = pts @ right, -(pts @ up)
        plans.append((name, view, faces, pf, sx.min(), sx.max(), sy.min(), sy.max()))
        ppb = min(ppb, (cell[0] - 16) / (sx.max() - sx.min()), (cell[1] - 40) / (sy.max() - sy.min()))
    cells = []
    for name, view, faces, pf, x0, x1, y0, y1 in plans:
        ox = cell[0] / 2 - (x0 + x1) / 2 * ppb
        oy = cell[1] - 14 - y1 * ppb
        img, z = raster([], view, ppb, cell, (ox, oy))
        g = int(oy)
        if 0 <= g < cell[1]:
            img[g:g + 1, :, :3] = (70, 64, 60)
        raster(pf, view, ppb, cell, (ox, oy), img, np.full(cell[::-1], -1e9), flat=(78, 84, 96))
        tr = []
        raster(faces, view, ppb, cell, (ox, oy), img, z, trans=tr)
        blend(img, z, tr)
        cells.append((name, Image.fromarray(img, "RGBA")))
    return cells, missing, ppb, (hi - lo)


def frame_strip(d, cell=300):
    """Close look without the scale figure: rest, front, half and full step, wind-up, half and full attack."""
    walk = lambda p, sfx="": next((w + sfx for w in p["walk"] if w != p["model"]), None)  # noqa: E731
    atk = lambda sfx: (lambda p: p["attack"] and p["attack"] + sfx)  # noqa: E731
    plans = [("rest", None, (35, 18)), ("front", None, (0, 6)), ("step/2", lambda p: walk(p, "_in"), (70, 10)),
             ("step", walk, (70, 10)), ("wind-up", atk("_wind"), (50, 12)), ("strike/2", atk("_in"), (50, 12)),
             ("strike", atk(""), (50, 12))]
    out = []
    sets = [(n, v, assemble(d, pick=p)[0]) for n, p, v in plans]
    ppb = 1e9
    for _, view, fs in sets:
        right, up, _c = camera(*view)
        pts = np.concatenate([f[0] for f in fs])
        ppb = min(ppb, (cell - 12) / np.ptp(pts @ right), (cell - 24) / np.ptp(pts @ up))
    for name, view, fs in sets:
        right, up, _c = camera(*view)
        pts = np.concatenate([f[0] for f in fs])
        sx, sy = pts @ right, -(pts @ up)
        img, z = raster([], view, ppb, (cell, cell), (0, 0))
        tr = []
        raster(fs, view, ppb, (cell, cell), (cell / 2 - (sx.min() + sx.max()) / 2 * ppb, cell - 6 - sy.max() * ppb), img, z, trans=tr)
        blend(img, z, tr)
        im = Image.fromarray(img, "RGBA")
        ImageDraw.Draw(im).text((4, 2), name, fill=(170, 160, 150))
        out.append(im)
    return out


# ------------------------------------------------------------------------------------------------ sheets
def font():
    try:
        from PIL import ImageFont
        for p in ("/usr/share/fonts/truetype/nanum/NanumGothicBold.ttf", "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
                  "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc", "/usr/share/fonts/noto-cjk/NotoSansCJK-Bold.ttc"):
            if Path(p).exists():
                return ImageFont.truetype(p, 16), ImageFont.truetype(p, 12)
        import glob
        for p in glob.glob("/usr/share/fonts/**/*CJK*", recursive=True) + glob.glob("/usr/share/fonts/**/*Nanum*", recursive=True):
            return ImageFont.truetype(p, 16), ImageFont.truetype(p, 12)
    except Exception:  # noqa: BLE001 - preview only
        pass
    from PIL import ImageFont
    return ImageFont.load_default(), ImageFont.load_default()


def sheet(entries, out, title, cell=(250, 250)):
    big, small = font()
    head = 40
    rowh = cell[1] + 30
    W = cell[0] * len(VIEWS)
    im = Image.new("RGBA", (W, head + rowh * len(entries)), (22, 20, 21, 255))
    dr = ImageDraw.Draw(im)
    dr.text((8, 10), title, fill=(240, 232, 210), font=big)
    for i, (mid, d, region, fname) in enumerate(entries):
        y = head + i * rowh
        cells, missing, ppb, size = render_mob(d, cell)
        rank = d.get("rank", "normal")
        if d.get("boss"):
            rank = f"{rank}/boss"
        txt = f"{mid}  {d.get('name', '')}  [{rank}]  base={d.get('entity')} x{base_scale(d):g}  " \
              f"size {size[0]:.1f}x{size[1]:.1f}x{size[2]:.1f} blk"
        dr.text((8, y + 6), txt, fill=(240, 232, 210), font=big)
        for j, (name, c) in enumerate(cells):
            im.paste(c, (j * cell[0], y + 28))
            dr.text((j * cell[0] + 6, y + 32), name, fill=(170, 160, 150), font=small)
            dr.line([(j * cell[0], y + 28), (j * cell[0], y + 28 + cell[1])], fill=(16, 14, 15), width=2)
        if missing:
            dr.text((8, y + 28 + cell[1] - 18), "NOT IN PACK (skipped in game): " + ", ".join(missing),
                    fill=(255, 80, 80), font=small)
    out.parent.mkdir(parents=True, exist_ok=True)
    im.convert("RGB").save(out, optimize=True)
    return out


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv)
    cell = 250
    if "--cell" in argv:  # bigger cells for a close look: --cell 420 id ...
        i = argv.index("--cell")
        cell = int(argv[i + 1])
        del argv[i:i + 2]
    mobs = load_mobs()
    if "--frames" in argv:  # --frames out.png id ...: every pose, close up
        i = argv.index("--frames")
        rows = [(m[0], frame_strip(m[1])) for m in mobs if m[0] in argv[i + 2:]]
        im = Image.new("RGB", (300 * 7, 300 * len(rows)))
        for y, (mid, cs) in enumerate(rows):
            for x, c in enumerate(cs):
                im.paste(c.convert("RGB"), (x * 300, y * 300))
            ImageDraw.Draw(im).text((60, y * 300 + 2), mid, fill=(240, 232, 210))
        im.save(argv[i + 1])
        return
    OUT.mkdir(parents=True, exist_ok=True)
    if argv:
        pick = [m for m in mobs if m[0] in argv]
        print(sheet(pick, OUT / "picked.png", "picked", (cell, cell)))
        return 0
    per = 6
    written = []
    for n, (key, label) in enumerate(REGIONS, 1):
        group = [m for m in mobs if m[2] == key]
        if key == "world_boss":
            continue
        if key == "belfry":
            group += [m for m in mobs if m[2] == "world_boss"]
        chunks = [group[i:i + per] for i in range(0, len(group), per)]
        for k, ch in enumerate(chunks, 1):
            suffix = f"_{k}" if len(chunks) > 1 else ""
            out = OUT / f"{n:02d}_{key}{suffix}.png"
            written.append(sheet(ch, out, f"{label} ({key}) {k}/{len(chunks)}  -  composite as assembled in game, "
                                          f"grey = 2-block player", (cell, cell)))
    for w in written:
        print(w)
    print(f"{len(mobs)} mobs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
