#!/usr/bin/env python3
"""Close-up sheets of the remade chapter-7 bosses (docs/modules/mob_remake.md §6.2): every frame of every part as the
game assembles it (same placement math as preview_mobs.py / BodyMath.transform), from several sides, plus a
side-by-side with the user's concept art.

    python3 tools/pack/preview_boss_remake.py [velkar] [archbishop_serban]

Frames per state come from the mob's ``body:`` parts and its ``boss.phases[].frames`` (merged like
BossSpec.framesThrough). Output: resourcepack/build/previews/boss_remake/<mob>_{frames,views,concept}.png
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import preview_mobs as pm  # noqa: E402

ROOT = HERE.parents[1]
OUT = ROOT / "resourcepack" / "build" / "previews" / "boss_remake"
_C = ROOT / "docs" / "concepts" / "bosses"
CONCEPT = {mob: _C / f"{f}_turnaround.webp" for mob, f in {
    "bandit_king_bran": "01_bran", "cog_queen_clocara": "02_clokara", "mirror_queen_isera": "03_isera",
    "silent_king_orvin": "04_orvin", "bog_matron_hessa": "05_hesa", "devourer_amur": "06_amur",
    "archbishop_serban": "07_servan", "herald_of_silence": "08_herald", "sawmill_ox": "09_sawmill_bull",
    "dune_whale": "10_sandwhale", "ferry_crane": "11_ferry_crane", "pit_catcher": "12_catcher",
    "rift_millstone": "13_millstone", "rift_winch": "14_chain_winch", "rift_mirror_tailor": "15_glass_tailor",
    "rift_crypt_warden": "16_crypt_veteran", "rift_sluice_root": "17_root_keeper",
    "rift_choir_conductor": "18_conductor", "rift_tongueless_bell": "19_clapperless_bell",
    "rift_veil_fold": "20_veil_hem"}.items()}
CONCEPT |= {mob: ROOT / "docs" / "concepts" / "region" / f"{i:02d}_{mob}_turnaround.webp" for i, mob in enumerate(
    ("plowbadger", "nailback", "emptyshadow", "soundowl", "coldember", "spareleg", "undercloud", "gudrun", "rinomaren",
     "isolde", "ottma", "camillo", "ransha"), 1)}
CONCEPT["velkar"] = ROOT / "docs" / "concepts" / "velkar_concept_king.png"
NIGHT = (16, 16, 26)


def states(d):
    """[(label, [model per part])] for every frame the body can show, phases merged in order."""
    parts = pm.parts_of(d)
    base = [{"model": p["model"], "walk": list(p["walk"]), "attack": p["attack"], "cast": None} for p in parts]
    phases = (d.get("boss") or {}).get("phases") or []
    out = []
    merged = [dict(b) for b in base]
    for pi, ph in enumerate(phases or [{}]):
        for k, f in enumerate(ph.get("frames") or []):
            if f is None or k >= len(merged):
                continue
            for key in ("model", "attack", "cast"):
                if f.get(key):
                    merged[k][key] = f[key]
            if f.get("walk"):
                merged[k]["walk"] = list(f["walk"])
        if pi > 0 and not ph.get("frames"):
            continue
        tag = f"p{pi + 1} " if len(phases) > 1 else ""
        seen = []
        rows = [("rest", [m["model"] for m in merged])]
        n = max((len(m["walk"]) for m in merged), default=0)
        for i in range(n):
            rows.append((f"walk {i}", [m["walk"][i % len(m["walk"])] if m["walk"] else m["model"] for m in merged]))
        rows.append(("attack", [m["attack"] or m["model"] for m in merged]))
        if any(m["cast"] for m in merged):
            rows.append(("cast", [m["cast"] or m["attack"] or m["model"] for m in merged]))
        for label, models in rows:
            if models in seen or any(o[1] == models for o in out):
                continue
            seen.append(models)
            out.append((tag + label, models))
    return out


def faces_for(d, models):
    s = pm.base_scale(d)
    fs = []
    for p, mid in zip(pm.parts_of(d), models):
        at = [p["at"][0] * s, p["at"][1] * s, p["at"][2] * s]
        f = pm.part_faces(mid, at, p["scale"] * s)
        if f:
            fs += f
    return fs


def render(faces, view, cell, ppb, origin, bg):
    img = np.zeros((cell[1], cell[0], 4), np.uint8)
    img[..., :3] = bg
    img[..., 3] = 255
    z = np.full((cell[1], cell[0]), -1e9)
    g = int(origin[1])
    if 0 <= g < cell[1]:
        img[g:g + 1, :, :3] = (70, 64, 60)
    tr = []
    pm.raster(faces, view, ppb, cell, origin, img, z, trans=tr)
    pm.blend(img, z, tr)
    return Image.fromarray(img, "RGBA")


def grid(d, rows, views, cell, title, out, bg=pm.BG):
    big, small = pm.font()
    allf = [faces_for(d, m) for _, m in rows]
    pts = np.concatenate([f[0] for fs in allf for f in fs])
    lo, hi = pts.min(axis=0), pts.max(axis=0)
    lo[1] = min(lo[1], 0.0)
    half = max(np.hypot(pts[:, 0], pts[:, 2]).max(), 0.5)
    ppb = min((cell[0] - 12) / (2 * half), (cell[1] - 40) / (hi[1] - lo[1] + 0.2))
    W = cell[0] * len(views)
    head = 36
    rowh = cell[1] + 22
    im = Image.new("RGBA", (W, head + rowh * len(rows)), (22, 20, 21, 255))
    dr = ImageDraw.Draw(im)
    dr.text((8, 8), title, fill=(240, 232, 210), font=big)
    for i, ((label, models), fs) in enumerate(zip(rows, allf)):
        y = head + i * rowh
        dr.text((8, y + 2), f"{label}:  " + ", ".join(m.split("/")[-1] for m in models), fill=(200, 190, 170), font=small)
        for j, (vname, view) in enumerate(views):
            org = (cell[0] / 2, cell[1] - 16 - (-lo[1]) * ppb)
            c = render(fs, view, cell, ppb, org, bg)
            im.paste(c, (j * cell[0], y + 20))
            dr.text((j * cell[0] + 6, y + 24), vname, fill=(170, 160, 150), font=small)
    out.parent.mkdir(parents=True, exist_ok=True)
    im.convert("RGB").save(out, optimize=True)
    return out


def concept_sheet(d, mob, rows, out):
    """Concept image beside the rest frame at a similar framing (front-ish 3/4), day and night backgrounds."""
    cpath = CONCEPT.get(mob)
    cell = (560, 640)
    fs = faces_for(d, rows[0][1])
    pts = np.concatenate([f[0] for f in fs])
    lo, hi = pts.min(axis=0), pts.max(axis=0)
    # a long body (whale, pit lord, ox) gets a side view instead of the second quarter, and both are fitted whole
    long = hi[2] - lo[2] > 1.35 * (hi[1] - lo[1])
    shots = []
    for view, bg in (((20, 8), (46, 50, 62)), ((78, 6) if long else (-25, 8), NIGHT)):
        ya = np.radians(view[0])
        best = None
        for sgn in (1, -1):         # whichever way the raster turns, take the wider span
            u = pts[:, 0] * np.cos(ya) + sgn * pts[:, 2] * np.sin(ya)
            w = max(abs(u.min()), abs(u.max()))
            best = w if best is None else max(best, w)
        ppb = min((cell[1] - 60) / (hi[1] - lo[1] + .12 * (hi[2] - lo[2]) + .2), (cell[0] / 2 - 12) / best)
        shots.append(render(fs, view, cell, ppb, (cell[0] / 2, cell[1] / 2 + (hi[1] + lo[1]) / 2 * ppb), bg))
    a, b = shots
    parts = []
    if cpath and cpath.exists():
        c = Image.open(cpath).convert("RGBA")
        c = c.resize((int(c.width * cell[1] / c.height), cell[1]))
        parts.append(c)
    parts += [a, b]
    W = sum(p.width for p in parts)
    im = Image.new("RGBA", (W, cell[1] + 30), (22, 20, 21, 255))
    x = 0
    big, small = pm.font()
    dr = ImageDraw.Draw(im)
    labels = (["concept"] if len(parts) == 3 else []) + ["model 3/4 (left)", "model side, night bg" if long else "model 3/4 (right), night bg"]
    for p, lab in zip(parts, labels):
        im.paste(p, (x, 30))
        dr.text((x + 8, 6), lab, fill=(240, 232, 210), font=big)
        x += p.width
    im.convert("RGB").save(out, optimize=True)
    return out


def main(argv=None):
    argv = list(sys.argv[1:] if argv is None else argv) or ["velkar", "archbishop_serban"]
    mobs = {m[0]: m[1] for m in pm.load_mobs()}
    for mob in argv:
        d = mobs[mob]
        rows = states(d)
        views = [("3/4 front", (30, 10)), ("front", (0, 4)), ("side", (90, 0)), ("back 3/4", (200, 12))]
        print(grid(d, rows, views, (380, 460), f"{mob} - every frame as assembled in game (mob scale x part scale)",
                   OUT / f"{mob}_frames.png"))
        print(grid(d, rows[:1], [("3/4 front", (30, 10)), ("front", (0, 4)), ("3/4 left", (-35, 10)),
                                  ("side", (90, 0)), ("back", (180, 6)), ("from below", (20, -25))],
                   (520, 640), f"{mob} - rest pose close-up", OUT / f"{mob}_views.png"))
        print(concept_sheet(d, mob, rows, OUT / f"{mob}_concept.png"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
