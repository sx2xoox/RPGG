#!/usr/bin/env python3
"""Brother Ottma of the sunken chapel (docs/modules/mob_remake.md §11.11).

    python3 tools/pack/art/mob_ottma.py && python3 tools/pack/art/mob_finish.py ottma

Concept: docs/concepts/region/11_ottma_*.webp. 2.2 blocks tall, belly wider than his shoulders, cotton in both ears. His hammer is the
clapper of a bell. Second look: the robe is tied by its sleeves at the waist, and a rope scar runs from his left shoulder.
"""
from __future__ import annotations

from boss_kit import mottle, nrm
from duel_kit import E3, Man, arm, axes, eyes, fist, head, leg, panel, show, skirt, split
from mob_round import SIDE, V3, flat, rot

ID, F = "ottma", "14_duelists.yml"
M = Man(hip=28, hw=6.6, sy=49.5, sw=12.6, au=11.0, al=10.6, lu=12.0, ll=12.0, neck=54.0, ankle=4.6)

SKIN = mottle(["b3825f", "c99873", "dcae8a"], seed=230, f=.26, top=.08)
SKIND = mottle(["94674a", "a77a5a"], seed=231, f=.4)
BEARD = mottle(["35200f", "492e19", "5e3e25"], seed=232, f=.6, top=.1)
ROBE = mottle(["4a2f1e", "603f29", "765037", "8c6446"], seed=233, f=.24, top=.1)
ROBED = mottle(["332015", "44291b"], seed=234, f=.3)
ROPE = mottle(["a29a86", "c4bca8", "ddd7c6"], seed=235, f=.8, top=.12)
CLOG = mottle(["6f5128", "8f6d3a", "ab8850"], seed=236, f=.5, top=.16)
STRAP = mottle(["3b2616", "503522"], seed=237, f=.5)
BRONZE = mottle(["74491f", "976430", "b88344", "d0a262"], seed=238, f=.4, top=.18)
HAFT = mottle(["5a3a1b", "765027", "906838"], seed=239, f=.5, top=.12)
SCAR = mottle(["8a4a3a", "9d5a48"], seed=240, f=.6)
COTTON, MOUTH, TEETH, GLOWC = flat("efeeea"), flat("5a2c22"), flat("e4dfd4"), flat("ffd76a")


def pose(fr):
    p2, k, st = split(fr)
    K = dict(r=(17.0, 35.0, -8.5), rd=(.10, .97, .05), re=(0, 0, -1), l=(-18.5, 27.0, -4), rf=(7.0, 0, 0, -6), lf=(-7.0, 0, 0, 6))
    if p2:
        K.update(r=(20, 27.5, -6), rd=(.24, -.46, -.86), re=(0, -.8, .5), l=(-19, 26.5, -4))
    v = {"": {}, "a": {}, "b": {},
         "atk_wind": dict(o=(0, -2, 2), lean=(4, 46, 0), head=(-3, -40, 0), r=(17, 41, 2), rd=(.86, .22, .46), re=(.46, 0, -.88), l=(-21, 37, -9), rf=(9, 0, 6, -34), lf=(-8.5, 0, -5)),
         "atk_in": dict(o=(0, -3, -2), lean=(-6, 4, 0), head=(-2, -4, 0), r=(17, 40, -15), rd=(.66, .10, -.74), re=(-.74, 0, -.66), l=(-20, 37, 0), rf=(9, 0, 4, -20), lf=(-9, 0, -6)),
         "atk": dict(o=(0, -4, -4), lean=(-10, -40, 0), head=(0, 34, 0), r=(1, 38, -19), rd=(-.78, .05, -.62), re=(-.62, 0, .78), l=(-20, 36, 5), rf=(9.5, 0, 4, -30), lf=(-9, 0, -9)),
         "cast": dict(o=(0, 0, 0), lean=(6, 0, 0), head=(12, 0, 0), l=(-13, 62, -9), r=(18, 31, -5), rd=(.3, -.7, -.6)),
         "roll": dict(o=(0, -13, 0), lean=(-58, 0, 0), head=(-20, 0, 0), r=(14, 26, -13), rd=(-.4, -.3, .8), l=(-14, 27, -12), rf=(7, 0, 8, 0, -26), lf=(-7, 0, -5))}[k]
    K = {**K, **v}
    if st:
        K.update(rf=(7, 1.4 if st < 0 else 0, -6.4 * st, -6, 8 if st < 0 else -7), lf=(-7, 1.4 if st > 0 else 0, 6.4 * st, 6, 8 if st > 0 else -7), o=(.8 * st, -.5, 0), lean=(0, 4 * st, 2.5 * st), l=(-18.5, 27.4, -4 - 5 * st))
    return M.pose(fr, **K)


def body(s, P):
    p2 = P["p2"]
    C, sk = (SKIN, "k") if p2 else (ROBE, "")                       # a box keeps one paint in every frame: bare skin is boxes of its own
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch" + sk, (0, 47.4, 0), (11.0, 5.4, 7.0), C)
        s.box("ci" + sk, (0, 40.6, -.4), (11.6, 3.4, 8.0), C)
        # belly in steps
        for i, (w, h, z0, z1) in enumerate(((12.2, 6.4, -9.6, 7.8), (13.2, 5.0, -8.6, 7.0), (14.0, 3.4, -7.2, 5.6), (11.0, 5.6, -11.4, 0), (9.6, 4.7, -13.0, 0), (7.8, 3.7, -14.3, 0), (5.6, 2.6, -15.2, 0))):
            s.box(f"b{i}{sk}", (0, 37.4 - .16 * i, (z0 + z1) / 2), (w, h, (z1 - z0) / 2), C)
        s.box("bb" + sk, (0, 39.0, 5.6), (10.0, 7.4, 3.0), C)
        s.box("nk", (0, 53.4, 0), (4.6, 2.0, 4.4), SKIN)
        if not p2:
            # hood and cape lying round the neck, ring over ring
            for i, (y, w, d, h) in enumerate(((47.2, 12.6, 9.0, 1.5), (49.6, 12.2, 8.7, 1.6), (51.9, 10.4, 7.8, 1.5), (53.8, 8.2, 6.8, 1.2))):
                z = .3 * i
                s.box(f"hf{i}", (0, y - (.9 - .2 * i), -d + z), (w * .72, h, 1.2), ROBE if i % 2 == 0 else ROBE)
                s.box(f"hk{i}", (0, y, d + z), (w * .8, h, 1.3), ROBE)
                for x, e in SIDE:
                    s.box(f"hs{e}{i}", ((w - .6) * x, y, z), (1.3, h, d * .8), ROBE, rot(z=-9 * x))
                    s.box(f"hc{e}{i}", (w * .80 * x, y - .3, -d * .78 + z), (2.2, h, 1.6), ROBE, rot(y=36 * x))
                    s.box(f"hd{e}{i}", (w * .80 * x, y, d * .80 + z), (2.2, h, 1.6), ROBE, rot(y=-36 * x))
            s.box("ho", (0, 50.4, 9.6), (6.0, 2.6, 2.2), ROBE, rot(x=-16))
            s.box("hp", (0, 47.4, 9.8), (4.0, 1.6, 1.8), ROBED, rot(x=-10))
            s.box("fo", (0, 42.0, -8.6), (9.0, .5, .6), ROBED)
        else:
            for x, d in SIDE:
                s.box("pc" + d, (5.2 * x, 46.4, -7.0), (4.8, 3.2, 1.0), SKIN, rot(z=-3 * x))
                s.box("ps" + d, (5.4 * x, 43.0, -7.6), (4.4, .3, .5), SKIND)
                s.box("ni" + d, (6.2 * x, 44.8, -8.1), (.6, .5, .2), SKIND)
                s.box("tr" + d, (7.0 * x, 52.2, .4), (4.4, 1.2, 4.6), SKIN, rot(z=-16 * x))
            s.box("bn", (0, 35.6, -15.3), (.9, .6, .2), SKIND)
            for i in range(9):                                           # old rope burn: left shoulder to the breastbone
                s.box(f"sc{i}", (-9.6 + 1.35 * i, 51.0 - 1.35 * i, -7.4 - (.9 if i > 1 else 0)), (.9, .8, .45), SCAR, rot(z=-45))
    a = P["U"]
    at = skirt(s, P, 31.6, 7.6, (11.6, 9.0), (13.4, 9.8), ROBE, n=(5, 4), rows=3, th=.9)
    for i, (f, u) in enumerate((("f", -.62), ("f", -.18), ("f", .28), ("f", .70), ("b", -.5), ("b", 0), ("b", .5), ("r", 0), ("l", 0))):
        for r in range(2):                                               # folds
            o = {"f": V3(0, 0, -.9), "b": V3(0, 0, .9), "r": V3(.9, 0, 0), "l": V3(-.9, 0, 0)}[f]
            w = V3(.55, 0, 0) if f in "fb" else V3(0, 0, .55)
            v0, v1 = .25 + .37 * r, .25 + .37 * (r + 1)
            panel(s, f"fd{i}{r}", at(f, u, v0) + o - w, at(f, u, v0) + o + w, at(f, u, v1) + o - w, at(f, u, v1) + o + w, .5, ROBE)
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("rp", (0, 31.4, -.4), (12.9, 1.0, 10.5), ROPE, rot(x=3))
        s.box("pv", (0, 29.6, 0), (10.6, 2.6, 8.0), ROBED)
        if p2:                                                           # the top of the robe hanging inside out over the rope
            for x, d in SIDE:
                for i in range(4):
                    t = i / 3
                    s.box(f"rl{d}{i}", ((3.4 + 9.0 * t) * x, 31.8 + 2.8 * t, -13.4 + 5.6 * t), (2.8, 1.9 - .15 * i, 1.7), ROBE, rot(z=17 * x, y=26 * x * t))
                s.box("rs" + d, (13.6 * x, 33.4, 1.0), (1.6, 2.2, 7.0), ROBE, rot(z=8 * x))
                s.box("sl" + d, (14.4 * x, 24.6, -3.0), (1.7, 6.6, 2.4), ROBE, rot(z=5 * x))
                s.box("sm" + d, (15.0 * x, 17.6, -3.0), (2.0, 1.2, 2.7), ROBED, rot(z=5 * x))
            s.box("rb", (0, 33.6, 10.4), (11.4, 2.4, 1.6), ROBE)
    k = at("f", -.42, 0) + V3(0, -.6, -2.6)
    s.box("kn", k, (1.5, 1.4, 1.2), ROPE, P["B"])
    sw = {"atk_wind": 14, "atk": -16, "a": 4, "b": -4}.get(P["k"], 0)
    for i, (x, L) in enumerate(((.9, 5.6), (-1.6, 4.2))):
        q = P["B"] @ rot(z=sw + (3 if i else -2), x=-5)
        s.box(f"ke{i}", k + q @ V3(x, -L - .8, -.5), (.85, L, .7), ROPE, q)


def face(s, P):
    put, at, q = head(s, P, (5.4, 6.0, 6.0), SKIN)
    mad = P["k"].startswith("atk") or P["p2"]
    eyes(put, 7.0, 2.5, 1.2, .75, iris=flat("33211a"), brow=BEARD, bt=16 if mad else 3, by=1.6, bw=1.9)
    put("no", (0, 5.6), (1.2, 1.1), 1.6, SKIN)
    put("nn", (0, 4.8), (1.1, .4), 1.7, SKIND)
    # short beard
    put("m0", (0, 4.2), (2.7, .55), .8, BEARD)
    put("mo" + ("t" if P["k"].startswith("atk") else ""), (0, 3.2), (1.6, .5 if mad else .3), .3, TEETH if P["k"].startswith("atk") else MOUTH)
    put("m1", (0, 1.4), (3.2, 1.4), 1.0, BEARD)
    put("m2", (0, -.4), (1.9, 1.1), 1.1, BEARD)
    for x, d in SIDE:
        put("ms" + d, (2.8 * x, 3.0), (.7, 1.3), .8, BEARD)
        put("mt" + d, (4.6 * x, 3.6), (.9, 2.4), .7, BEARD)
        put("mu" + d, (3.0, 3.0), (2.4, 2.6), .7, BEARD, 0, x)
        put("mv" + d, (.6, 5.0), (.9, 1.6), .6, BEARD, 0, x)
        put("ea" + d, (-.8, 6.0), (1.2, 1.8), 1.2, SKIN, 0, x)
        put("co" + d, (-.7, 5.0), (.6, .6), 2.2, COTTON, 0, x)
        put("wr" + d, (3.8 * x, 6.0), (.5, .22), .25, SKIND)
    put("f0", (0, 9.8), (2.5, .22), .25, SKIND)
    s.box("top", at((0, 12.2, .2)), (4.6, .5, 5.2), SKIN, q)
    put("bk", (0, 6.6), (4.8, 4.6), .8, SKIN, 0, 2)


def limbs(s, P):
    p2 = P["p2"]
    C, sk = (SKIN, "k") if p2 else (ROBE, "")                       # a box keeps one paint in every frame: bare skin is boxes of its own
    for x, d in SIDE:
        e, h, S = P["E" + d], P["H" + d], P["S" + d]
        a = nrm(h - e)
        s.beam("au" + d + sk, S, e, 3.7 if p2 else 4.2, 3.9 if p2 else 4.4, C, over=1.4)
        s.box("sh" + d + sk, S, (3.9, 3.8, 4.4), C, P["R"] @ rot(z=-14 * x))
        if p2:
            s.beam("al" + d + sk, e, h - a * 1.0, 3.1, 3.3, SKIN, over=.8)
            u = nrm(e - S)
            s.beam("bi" + d, S + u * 3.4, e - u * 1.4, 4.0, 4.1, SKIN, over=0)
        else:
            s.beam("al" + d + sk, e, h - a * 3.4, 4.0, 4.2, ROBE, over=1.0)
            s.beam("cu" + d, h - a * 4.6, h - a * 2.2, 4.5, 4.7, ROBE, over=.2)
            s.beam("wr" + d, h - a * 3.0, h, 2.6, 2.8, SKIN, over=.2)
        fist(s, P, d, SKIN, 2.7, SKIND)
        leg(s, P, d, ROBED, SKIN, (3.6, 3.8), (3.3, 3.5))
        q, A = P["F" + d], P["A" + d]
        f = lambda v: A + q @ V3(*v)  # noqa: E731
        s.box("ft" + d, f((0, -1.3, -1.6)), (3.1, 1.4, 5.0), SKIN, q)
        for i in range(5):
            s.box(f"to{d}{i}", f(((i - 2) * 1.25 * -x, -1.5, -7.0 + .35 * i)), (.55, .85, 1.1), SKIN, q)
        s.box("st" + d, f((0, -.2, -2.8)), (3.35, .8, 1.3), STRAP, q @ rot(x=8))
        s.box("su" + d, f((0, .2, 1.8)), (3.45, .6, .9), STRAP, q)
        s.box("cl" + d, f((0, -3.0, -2.2)), (3.9, .6, 6.4), CLOG, q)
        for i, z in enumerate((-5.6, 1.6)):
            s.box(f"cm{d}{i}", f((0, -4.0, z)), (3.5, .6, 1.2), CLOG, q)


def held(s, P):
    # hammer: a bell's clapper on a haft, 1.9 blocks with a head of 0.7
    q, h = P["Qr"], P["Hr"]
    b = lambda n, c, hs, m, r=E3: s.box(n, h + q @ V3(c[0], c[1] - 6, c[2]), hs, m, q @ r)  # noqa: E731
    b("ha", (0, 9.0, 0), (1.25, 20.5, 1.25), HAFT)
    b("hb", (0, -12.0, 0), (1.9, 1.8, 1.9), BRONZE)
    b("hc", (0, 24.6, 0), (2.2, 1.4, 2.2), BRONZE)
    b("hd", (0, 27.4, 0), (4.4, 1.6, 6.0), BRONZE)
    b("he", (0, 33.6, 0), (5.6, 4.9, 8.4), BRONZE)
    b("hf", (0, 33.6, 0), (6.3, 3.6, 7.2), BRONZE)
    b("hg", (0, 39.4, 0), (4.4, 1.0, 6.4), BRONZE)
    b("hh", (0, 41.0, 0), (1.6, 1.0, 1.6), BRONZE)
    for z in (-1, 1):
        b(f"hi{z}", (0, 33.6, 8.6 * z), (4.2, 3.6, .8), BRONZE)
    # handbell, hanging from his left hand (level whatever the hand does)
    sw = {"atk_wind": (0, 26), "atk": (-22, -20), "atk_in": (-16, 0), "cast": (0, 24), "a": (6, 0), "b": (-6, 0)}.get(P["k"], (0, 0))
    r = rot(x=sw[0], z=sw[1])
    c = P["Hl"]
    g = lambda n, v, hs, m, gl=0: s.box(n, c + r @ V3(*v), hs, m, r, glow=gl)  # noqa: E731
    g("b0", (0, -2.4, 0), (.9, 3.2, .9), HAFT)
    g("b1", (0, -5.6, 0), (1.9, .7, 1.9), BRONZE)
    g("b2", (0, -7.6, 0), (2.7, 1.7, 2.7), BRONZE)
    g("b3", (0, -10.4, 0), (3.3, 1.5, 3.3), BRONZE)
    g("b4", (0, -12.3, 0), (4.2, .7, 4.2), BRONZE)
    g("b5", (0, -13.2, 0), (2.9, .4, 2.9), GLOWC, 15)
    g("b6", (0, -14.0, 0), (1.1, .8, 1.1), GLOWC, 15)


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("held", held))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
