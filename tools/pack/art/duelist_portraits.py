#!/usr/bin/env python3
"""Dialogue portraits of the six duelists, taken from their own bodies (they wear no skin): head and shoulders from the
front right, looking towards the text like every other portrait.

    python3 tools/pack/art/duelist_portraits.py   -> resourcepack/textures/portrait/<name>.png (48x48)

Then ``python3 tools/pack/gen/portraits.py --write-decl``."""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path[:0] = [str(Path(__file__).resolve().parents[1]), str(Path(__file__).resolve().parent)]
import preview_mobs as PM  # noqa: E402
from rpack.palette import Palette  # noqa: E402
from gen.portraits import REGION_BG  # noqa: E402

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "resourcepack" / "textures" / "portrait"
S, K = 48, 6
# region, px per block, height of the frame's middle, sideways shift in px
WHO = {"gudrun": ("hushed_tundra", 56, 1.70, 0), "rinomaren": ("whispering_fields", 62, 1.42, 0), "isolde": ("glass_dunes", 58, 1.56, 0),
       "ottma": ("ashen_mire", 50, 1.76, 0), "camillo": ("ashen_mire", 56, 1.56, 0), "ransha": ("glass_dunes", 62, 1.36, 0)}
# seen from the other side: his fringe hangs over the left eye
TURN = {"rinomaren": -14}
# arms and what they hold cross in front of the face from here
SKIP = {"gudrun": ("sword",), "rinomaren": ("arms",), "isolde": ("slates", "staff"), "ottma": ("held",), "camillo": ("chain",), "ransha": ("fans",)}


def snap(pal, px):
    """Every pixel in the nearest colour of the master palette (the eye minds brightness more than hue)."""
    cols = np.array(sorted(pal.rgb_set), float)
    w = np.array([2, 4, 3.])
    d = ((px[:, None, :3].astype(float) - cols[None]) ** 2 * w).sum(-1)
    res = px.copy()
    res[:, :3] = cols[d.argmin(1)]
    return res


def portrait(pal, d, name):
    region, ppb, mid, dx = WHO[name]
    d = dict(d, body=dict(d["body"], parts=[p for p in d["body"]["parts"] if not any(f"_{s}_" in p["model"] for s in SKIP[name])]))
    faces, missing = PM.assemble(d)
    assert faces and not missing, (name, missing)
    n = S * K
    img = np.zeros((n, n, 4), np.uint8)
    z = np.concatenate([f[0] for f in faces])
    front = z[(z[:, 1] > mid - .15)]
    view = (TURN.get(name, 24), 8)
    r, u, _ = PM.camera(*view)
    c = np.array([(front[:, 0].min() + front[:, 0].max()) / 2, mid, np.median(front[:, 2])])
    img, zb = PM.raster(faces, view, ppb * K, (n, n), (n / 2 - c @ r * ppb * K + dx * K, n / 2 + c @ u * ppb * K), img=img)
    # one colour a pixel: the commonest of its samples, a figure pixel when half of them are
    out = np.zeros((S, S, 4), np.uint8)
    lum = np.array([.3, .59, .11])
    for y in range(S):
        for x in range(S):
            q = img[y * K:y * K + K, x * K:x * K + K].reshape(-1, 4)
            q = q[q[:, 3] > 0]
            if len(q) >= K * K / 2:
                q = q[:, :3].astype(float)
                m = np.median(q @ lum)
                out[y, x, :3] = q[np.argmin(np.abs(q @ lum - m))]
                out[y, x, 3] = 255
    a = out[..., 3] > 0
    grow = a.copy()
    grow[1:] |= a[:-1]; grow[:-1] |= a[1:]; grow[:, 1:] |= a[:, :-1]; grow[:, :-1] |= a[:, 1:]
    res = np.zeros((S, S, 4), np.uint8)
    top, low = (pal.rgb(k) for k in REGION_BG[region])
    res[..., :3] = np.where(np.arange(S)[:, None, None] < 26, top, low)
    res[..., 3] = 255
    res[grow & ~a, :3] = pal.rgb("ink.1")
    res[a] = snap(pal, out[a])
    return Image.fromarray(res)


def main():
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    mobs = {m[0]: m[1] for m in PM.load_mobs()}
    OUT.mkdir(parents=True, exist_ok=True)
    for n in WHO:
        portrait(pal, mobs[n], n).save(OUT / f"{n}.png")


if __name__ == "__main__":
    main()
