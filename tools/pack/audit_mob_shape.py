#!/usr/bin/env python3
"""Looks for unintended left/right asymmetry and for broken motion in the raw mob sculpts (resourcepack/mob_src).

    python3 tools/pack/audit_mob_shape.py [mob substring ...]

Per mob it lists
  asym   parts of the rest frame without a mirror partner (share of the body's volume; weapons and ornaments worn on
         one side are fine, half an ear is not) and pairs whose two sides are painted clearly differently;
  gap    parts that touch the body at rest and hang loose in a walk or attack frame;
  sink   frames whose lowest point is well under or over the ground compared with the rest frame;
  gait   walk frames that swing one side clearly further than the other.
It judges nothing: read the list next to preview_mobs.py --frames.
"""
import json
import os
import sys
from multiprocessing import Pool
from pathlib import Path

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
import numpy as np
import yaml
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "resourcepack" / "mob_src"
SIGN = np.array([[x, y, z] for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)], float)


def matrix(rot):
    if not rot:
        return np.eye(3), np.zeros(3)
    if "axis" in rot:
        a = {"x": 0., "y": 0., "z": 0., rot["axis"]: rot["angle"]}
    else:
        a = {k: rot.get(k, 0) for k in "xyz"}
    r = np.eye(3)
    for ax in "xyz":
        t = np.radians(a[ax])
        c, s = np.cos(t), np.sin(t)
        m = {"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[ax]
        r = np.array(m) @ r
    return r, np.array(rot["origin"], float)


class Box:
    def __init__(self, e, i):
        self.name = e.get("name", str(i))
        lo, hi = np.array(e["from"], float), np.array(e["to"], float)
        r, o = matrix(e.get("rotation"))
        if "matrix" in e:
            r = np.array(e["matrix"], float).reshape(3, 3)
        self.r, self.h = r, np.abs(hi - lo) / 2
        self.c = r @ ((lo + hi) / 2 - o) + o
        self.p = self.c + (SIGN * self.h) @ r.T
        self.vol = float(np.prod(np.maximum(self.h * 2, .3)))
        self.faces = e["faces"]


def load(mid):
    f = SRC / "models" / f"{mid}.json"
    if not f.exists():
        return None, None
    doc = json.loads(f.read_text())
    return [Box(e, i) for i, e in enumerate(doc["elements"])], doc


def cloud(a, b):
    return np.linalg.norm(a[:, None] - b[None], axis=2).min(1).max()


def colour(img, b, size):
    s = np.zeros(3)
    n = 0
    for f in b.faces.values():
        u = np.array(f["uv"], float) / 16 * np.array([img.shape[1], img.shape[0]] * 2)
        x0, x1 = sorted((int(u[0]), int(np.ceil(u[2]))))
        y0, y1 = sorted((int(u[1]), int(np.ceil(u[3]))))
        px = img[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)].reshape(-1, 4)
        px = px[px[:, 3] > 0]
        s += px[:, :3].sum(0)
        n += len(px)
    return s / max(1, n)


def gap(a, b):
    """Separation of two boxes along their face axes (negative = overlap)."""
    d = b.c - a.c
    return max(abs(d @ ax) - (np.abs(a.r.T @ ax) @ a.h) - (np.abs(b.r.T @ ax) @ b.h) for ax in np.concatenate([a.r.T, b.r.T]))


def look(ident, part, out):
    mid = part["model"].split("/", 1)[1]
    rest, doc = load(mid)
    if not rest:
        return
    total = sum(b.vol for b in rest)
    mir = np.array([-1, 1, 1.])
    lone, tint = [], []
    tex = SRC / "textures" / (doc["textures"]["0"].split("mob_body/")[1] + ".png")
    img = np.asarray(Image.open(tex).convert("RGBA")).astype(float)
    axis = 8.0
    for b in rest:
        q = b.p * mir + [2 * axis, 0, 0]
        best = min(rest, key=lambda o: cloud(q, o.p) + cloud(o.p, q))
        d = max(cloud(q, best.p), cloud(best.p, q))
        if d > .7:
            lone.append((b.vol / total, b.name, round(d, 1)))
        elif best is not b and b.c[0] < best.c[0]:
            k = np.abs(colour(img, b, 0) - colour(img, best, 0)).max()
            if k > 42:
                tint.append((b.name, best.name, int(k)))
    lone.sort(reverse=True)
    if lone:
        out.append(f"  asym {sum(v for v, *_ in lone):4.0%} " + ", ".join(f"{n}({v:.0%},{d})" for v, n, d in lone[:9]))
    if tint:
        out.append("  tint " + ", ".join(f"{a}/{b}:{k}" for a, b, k in tint[:6]))
    # which boxes touch at rest
    n = len(rest)
    touch = []
    for i in range(n):
        near = [(gap(rest[i], rest[j]), j) for j in range(n) if j != i]
        near = sorted(near)[:3]
        touch.append([(g, j) for g, j in near if g < .15])
    walk = [w.split("/", 1)[1] for w in part.get("walk") or [] if w != part["model"]]
    frames = dict.fromkeys(walk + ([part["attack"].split("/", 1)[1]] if part.get("attack") else []))
    low = min(b.p[:, 1].min() for b in rest)
    for fr in frames:
        els, _ = load(fr)
        if not els:
            continue
        if len(els) == n:
            loose = []
            for i in range(n):
                if touch[i]:
                    g = min(gap(els[i], els[j]) for _, j in touch[i])
                    if g > .5:
                        loose.append((round(g, 1), rest[i].name))
            if loose:
                loose.sort(reverse=True)
                out.append(f"  gap  {fr[len(mid):] or fr}: {len(loose)}x " + ", ".join(f"{b}({a})" for a, b in loose[:6]))
        lo = min(b.p[:, 1].min() for b in els)
        if abs(lo - low) > 1.2:
            out.append(f"  sink {fr[len(mid):] or fr}: {lo - low:+.1f}")
    if len(frames) >= 2 and len(walk) >= 2:
        a, _ = load(walk[0])
        b, _ = load(walk[-1])
        if a and b and len(a) == len(b) == n:
            sw = [np.array([np.linalg.norm(x.c - r.c) for x, r in zip(k, rest)]) for k in (a, b)]
            m = [s.max() for s in sw]
            if min(m) < .5 * max(m) or max(m) < .5:
                out.append(f"  gait swing a {m[0]:.1f} / b {m[1]:.1f}")


def job(a):
    ident, part = a
    out = []
    look(ident, part, out)
    return "\n".join([f"{ident} {part['model'].split('/', 1)[1]}"] + out) if out else ""


def main():
    pick = sys.argv[1:]
    todo = [(ident, part) for f in sorted((ROOT / "plugin/src/main/resources/content/mobs").glob("*.yml"))
            for ident, m in (yaml.safe_load(f.read_text(encoding="utf-8")) or {}).items()
            if isinstance(m, dict) and "body" in m and (not pick or any(p in ident for p in pick))
            for part in m["body"].get("parts") or []]
    with Pool(3) as pool:
        for t in pool.imap(job, todo):
            if t:
                print(t, flush=True)


if __name__ == "__main__":
    main()
