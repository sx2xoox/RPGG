#!/usr/bin/env python3
"""How big every mob is drawn against how big its hit box is.

    python3 tools/pack/audit_mob_size.py [--all]

draw   width x height x length of the body in blocks (all of it, rest pose);
core   the same without the thin outer parts (the middle 90 % of the painted surface);
box    hit box of the base entity at that scale (what players hit and what has to fit through doors);
Flags  THIN   the box is much narrower than the core: blows on the visible body miss;
       FAT    the box is much wider than the core: the mob is hit, and gets stuck, beside its body;
       SHORT / TALL   the same for the height;
       DOOR   an ordinary mob that does not fit the 3 x 4 doors of a rift.
Without --all only flagged mobs and bosses are listed.
"""
import collections
import os
import sys
from multiprocessing import Pool
from pathlib import Path

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import preview_mobs as pm  # noqa: E402

# vanilla hit boxes (width, height); babies are half
BOX = {"zombie": (.6, 1.95), "husk": (.6, 1.95), "drowned": (.6, 1.95), "skeleton": (.6, 1.99), "stray": (.6, 1.99),
       "bogged": (.6, 1.99), "wither_skeleton": (.7, 2.4), "pillager": (.6, 1.95), "vindicator": (.6, 1.95),
       "evoker": (.6, 1.95), "witch": (.6, 1.95), "illusioner": (.6, 1.95), "piglin": (.6, 1.95), "piglin_brute": (.6, 1.95),
       "zombified_piglin": (.6, 1.95), "zombie_villager": (.6, 1.95), "villager": (.6, 1.95), "iron_golem": (1.4, 2.7),
       "ravager": (1.95, 2.2), "spider": (1.4, .9), "cave_spider": (.7, .5), "silverfish": (.4, .3), "endermite": (.4, .3),
       "pig": (.9, .9), "wolf": (.6, .85), "fox": (.6, .7), "goat": (.9, 1.3), "sheep": (.9, 1.3), "cow": (.9, 1.4),
       "polar_bear": (1.4, 1.4), "hoglin": (1.4, 1.4), "zoglin": (1.4, 1.4), "vex": (.4, .8), "allay": (.35, .6),
       "phantom": (.9, .5), "bat": (.5, .9), "bee": (.7, .6), "blaze": (.6, 1.8), "breeze": (.6, 1.77), "slime": (.52, .52),
       "magma_cube": (.52, .52), "enderman": (.6, 2.9), "warden": (.9, 2.9), "creeper": (.6, 1.7), "chicken": (.4, .7),
       "rabbit": (.4, .5), "parrot": (.5, .9), "frog": (.5, .5), "strider": (.9, 1.7), "horse": (1.4, 1.6),
       "snow_golem": (.7, 1.9), "ghast": (4, 4), "guardian": (.85, .85), "turtle": (1.2, .4), "axolotl": (.75, .42),
       "armadillo": (.7, .65), "creaking": (.9, 2.7), "cat": (.6, .7), "ocelot": (.6, .7), "panda": (1.3, 1.25), "llama": (.9, 1.87)}


def measure(entry):
    mid, d, _, f = entry
    faces, _ = pm.assemble(d)
    if not faces:
        return None
    lo, hi = pm.extent(faces)
    c = np.array([np.mean(x[0], axis=0) for x in faces])
    a = np.array([np.linalg.norm(np.cross(x[0][1] - x[0][0], x[0][-1] - x[0][0])) for x in faces])
    core = []
    for k in range(3):
        o = np.argsort(c[:, k])
        w = np.cumsum(a[o]) / a.sum()
        core.append((c[o[np.searchsorted(w, .05)], k], c[o[min(len(o) - 1, np.searchsorted(w, .95))], k]))
    s = pm.base_scale(d) * float((d.get("body") or {}).get("box", 1)) * (.5 if d.get("baby") else 1)
    bw, bh = BOX.get(d["entity"], (np.nan, np.nan))
    return (mid, d, f, hi - lo, np.array([b - a_ for a_, b in core]), core, (bw * s, bh * s), hi[1])


def main():
    mobs = pm.load_mobs()
    with Pool(3) as p:
        rows = [r for r in p.imap(measure, mobs, 4) if r]
    n = collections.Counter()
    for mid, d, f, draw, core, span, (bw, bh), top in rows:
        flags = []
        wide = (core[0] + core[2]) / 2 if core[2] < 2 * core[0] else core[0] * 1.2
        if np.isnan(bw):
            flags.append("?" + d["entity"])
        if bw < wide * .62 and wide - bw > .35:
            flags.append("THIN")
        if bw > max(core[0], core[2]) * 1.35 and bw > .8:
            flags.append("FAT")
        if bh < span[1][1] * .72 and span[1][1] - bh > .4:
            flags.append("SHORT")
        if bh > top * 1.35 and bh - top > .5:
            flags.append("TALL")
        boss = "boss" in str(d.get("rank", ""))
        if not boss and (bw > 2.9 or bh > 3.95):
            flags.append("DOOR")
        n.update(flags)
        if flags or boss or "--all" in sys.argv:
            print(f"{mid:26s}{d['entity']:12s}x{pm.base_scale(d):<5.2f} draw {draw[0]:5.1f}x{draw[1]:4.1f}x{draw[2]:5.1f}"
                  f"  core {core[0]:4.1f}x{span[1][1]:4.1f}x{core[2]:4.1f}  box {bw:4.1f}x{bh:4.1f}  {'BOSS ' if boss else ''}{' '.join(flags)}")
    print(len(rows), "mobs", dict(n))


if __name__ == "__main__":
    main()
