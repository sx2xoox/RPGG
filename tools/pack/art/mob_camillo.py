#!/usr/bin/env python3
"""Camillo of the ember ferry (docs/modules/mob_remake.md §11.12).

    python3 tools/pack/art/mob_camillo.py && python3 tools/pack/art/mob_finish.py camillo

Concept: docs/concepts/region/12_camillo_*.webp. 1.9 blocks tall with long arms. Five blocks of chain: a hook at one end, a small anchor at
the other, the middle wound round his left arm. Second look: the arm is bare and he holds the chain in both hands.
"""
from __future__ import annotations

import math

import numpy as np

from boss_kit import grain, mottle, nrm
from duel_kit import E3, Man, arm, axes, boot, eyes, fist, head, leg, palm, panel, show, split
from mob_round import SIDE, V3, flat, look, rot

ID, F = "camillo", "14_duelists.yml"
M = Man(hip=27, hw=4.8, sy=44.0, sw=10.4, au=10.6, al=10.8, lu=11.7, ll=11.7, neck=47.2, ankle=3.8)

SKIN = mottle(["8c5836", "a86d45", "c08357", "d09668"], seed=250, f=.24, top=.08)
SKIND = mottle(["6f432a", "835134"], seed=251, f=.4)
HAIR = grain(["121314", "1d1f20", "2b2d2e", "3d4041"], seed=252, axis=1)
VEST = mottle(["151c26", "1f2935", "2a3746", "394a5b"], seed=253, f=.24, top=.14)
SHIRT = mottle(["38342e", "47423a", "565047"], seed=254, f=.3)
RUBBER = mottle(["212024", "2d2c31", "3a393f", "4b4a52"], seed=255, f=.24, top=.14)
JEAN = mottle(["1f3450", "2b4666", "39597d", "4a6c90"], seed=256, f=.24, top=.1)
BOOT = mottle(["1a1f29", "252c38", "333c4a"], seed=257, f=.3, top=.14)
CHAIN = mottle(["3a3b3f", "515357", "6b6d72", "878a8f"], seed=258, f=.6, top=.2)
STEEL = mottle(["4a4c50", "63666b", "7f8287"], seed=259, f=.5, top=.2)
MOUTH, TEETH = flat("3a1814"), flat("e8e2d2")


def pose(fr):
    p2, k, st = split(fr)
    K = dict(r=(16.0, 24.0, -3), l=(-16.0, 25.0, -2.5), rd=(0, -1, 0), rf=(5.4, 0, 0, -4), lf=(-5.4, 0, 0, 4))
    if p2:
        K = dict(o=(0, -4, 0), lean=(-10, 16, 0), head=(-2, -14, 0), r=(4.5, 28, -15), rd=(.86, -.2, -.45), re=(0, -1, 0), l=(-15.5, 38, -11), ld=(-.7, .3, .3), le=(0, -1, 0), rf=(9, 0, 2, -22), lf=(-9, 0, -3, 16))
    v = {"": {}, "a": {}, "b": {},
         "atk_wind": dict(o=(0, -3, 1), lean=(5, -14, 0), head=(-4, 12, 0), r=(15, 60, 2), rd=(.3, .9, .3), er=(1, -.5, .1), l=(-19, 31, -9), rf=(9, 0, 4, -24), lf=(-9, 0, -3, 14)),
         "atk_in": dict(o=(0, -3, -1), lean=(-4, 6, 0), head=(-2, -4, 0), r=(10, 63, -7), rd=(0, .9, -.4), er=(1, -.3, -.1), l=(-19, 33, -4), rf=(9, 0, 5, -24), lf=(-9, 0, -5, 10)),
         "atk": dict(o=(0, -5, -5), lean=(-24, 18, 0), head=(12, -12, 0), r=(3, 42, -21), rd=(0, -.1, -1), l=(-17, 34, 4), rf=(9, 0, 8, -30, -14), lf=(-8, 0, -11, 6)),
         "cast": dict(o=(0, -5, 0), lean=(-20, 0, 0), head=(16, 0, 0), r=(12, 22, -13), rd=(0, -1, -.2), l=(-14, 24, -12), rf=(9, 0, 3, -20), lf=(-9, 0, -2, 20)),
         "roll": dict(o=(0, -12.5, 0), lean=(-60, 0, 0), head=(-20, 0, 0), r=(11, 22, -13), rd=(-.3, -.3, .9), l=(-11, 23, -12), rf=(5.5, 0, 7, 0, -26), lf=(-5.5, 0, -4))}[k]
    if p2 and k in ("atk_wind", "atk_in", "atk"):
        v = {"atk_wind": dict(o=(0, -5, 2), lean=(-2, -40, 0), head=(-4, 36, 0), r=(16, 36, -3), rd=(.8, 0, .6), l=(4, 36, -14), ld=(-1, 0, 0), rf=(9, 0, 7, -34), lf=(-9, 0, -4, 6)),
             "atk_in": dict(o=(0, -4, -2), lean=(-10, 4, 0), head=(-2, -2, 0), r=(10, 42, -17), rd=(.6, .1, -.8), l=(-8, 39, -14), ld=(-1, 0, 0), rf=(9, 0, 5, -26), lf=(-9, 0, -6, 6)),
             "atk": dict(o=(0, -6, -5), lean=(-18, 40, 0), head=(4, -32, 0), r=(-3, 36, -20), rd=(-.6, -.1, -.8), l=(-17, 37, -6), ld=(-.9, 0, .4), rf=(9, 0, 8, -34, -14), lf=(-9, 0, -10, 4))}[k]
    K = {**K, **v}
    if st:
        w = 8 if p2 else 5.4
        K.update(rf=(w, 1.6 if st < 0 else 0, -7.4 * st, -6, 10 if st < 0 else -9), lf=(-w, 1.6 if st > 0 else 0, 7.4 * st, 6, 10 if st > 0 else -9), o=(0, K.get("o", (0, 0, 0))[1] - .7, 0))
        a = K.get("lean", (0, 0, 0))
        K["lean"] = (a[0] - 2, a[1] + 5 * st, 0)
        if not p2:
            K["r"], K["l"] = (16, 24.4, -3 + 3 * st), (-16, 25, -2.5 - 5 * st)
    return M.pose(fr, **K)


def body(s, P):
    with s.turn(P["R"], V3(0, M.hip, 0), P["O"]):
        s.box("ch", (0, 40.6, 0), (7.6, 5.8, 4.6), SHIRT)
        s.box("wa", (0, 32.6, 0), (7.4, 3.0, 4.4), SHIRT)
        s.box("nk", (0, 46.8, .2), (3.5, 2.0, 3.3), SKIN)
        s.box("nc", (0, 44.9, -4.4), (2.8, 1.3, .6), SKIN)
        s.box("nd", (0, 43.2, -4.5), (1.4, .8, .5), SKIN)
        for x, d in SIDE:
            s.box("vf" + d, (5.6 * x, 39.4, -4.5), (2.9, 6.4, 1.0), VEST, rot(y=-4 * x))
            s.box("vg" + d, (4.4 * x, 44.8, -4.4), (1.7, 2.3, .9), VEST, rot(z=18 * x))
            s.box("vh" + d, (5.7 * x, 38.0, -5.4), (2.6, .35, .3), RUBBER)
            s.box("vs" + d, (8.2 * x, 39.0, 0), (.9, 6.2, 5.0), VEST)
            s.box("vt" + d, (6.4 * x, 46.4, 0), (2.8, .9, 4.8), VEST, rot(z=-9 * x))
        s.box("vb", (0, 39.8, 4.5), (8.0, 6.9, 1.0), VEST)
        s.box("vc", (0, 46.2, 4.2), (4.2, 1.0, 1.0), VEST)
        s.box("vd", (0, 41.8, 5.6), (5.0, 3.0, .4), VEST)
    with s.turn(P["B"], V3(0, M.hip, 0), P["O"]):
        s.box("pv", (0, 26.6, 0), (7.0, 3.0, 4.2), JEAN)
        s.box("be", (0, 29.8, 0), (8.0, 1.3, 5.2), RUBBER)
        s.box("bu", (0, 29.8, -5.6), (2.5, 1.5, .5), STEEL)
        s.box("bv", (0, 29.8, -6.0), (1.7, .8, .3), RUBBER)
    U = P["U"]
    kz = lambda d: min(0, P["K" + d][2] - P["O"][2] + 1.4)  # noqa: E731
    both = min(kz("r"), kz("l")) * .8                                    # apron: a broad piece in front, narrower ones round the hips
    f = V3(0, 0, both)
    for sg, n, z in ((-1, "f", -5.4), (1, "b", 5.2)):
        g = f if sg < 0 else V3(0, 0, 0)
        panel(s, "ap" + n, U((4.4, 29, z)), U((-4.4, 29, z)), U((5.4, 18.6, z + .8 * sg)) + g, U((-5.4, 18.6, z + .8 * sg)) + g, .6, RUBBER)
    for x, d in SIDE:
        g = V3(1.4 * x if P["p2"] or P["k"].startswith("atk") else 0, 0, kz(d))
        panel(s, "as" + d, U((8.0 * x, 29, -4.9)), U((4.4 * x, 29, -5.2)), U((10.2 * x, 19.4, -5.4)) + g, U((5.6 * x, 19.0, -5.9)) + g, .6, RUBBER)
        panel(s, "at" + d, U((8.3 * x, 29, 4.6)), U((8.3 * x, 29, -4.6)), U((10.0 * x, 19.6, 5.2)) + g * .3, U((10.0 * x, 19.6, -5.2)) + g, .55, RUBBER)
        panel(s, "au" + d, U((8.0 * x, 29, 4.9)), U((4.4 * x, 29, 5.0)), U((9.6 * x, 19.4, 5.6)), U((5.6 * x, 19.0, 5.9)), .55, RUBBER)


def face(s, P):
    put, at, q = head(s, P, (5.2, 6.2, 5.6), SKIN)
    mad = P["p2"] or P["k"].startswith("atk")
    eyes(put, 7.0, 2.6, 1.3, .75, iris=flat("231712"), brow=HAIR, bt=15 if mad else 8, by=1.4, bw=2.1, lid=SKIND)
    put("no", (0, 5.2), (1.2, 1.4), 1.5, SKIN)
    put("nn", (0, 4.3), (1.2, .4), 1.6, SKIND)
    w = .85 if P["k"].startswith("atk") else .6
    put("mo", (0, 2.7), (2.1, w), .3, MOUTH)
    for i, x in enumerate((1.5, .6, -1.4)):                              # the gap is where a tooth is gone
        put(f"te{i}", (x, 2.75), (.42, w * .7), .5, TEETH)
    put("cn", (0, .9), (2.8, .9), .7, SKIN)
    for x, d in SIDE:
        put("jw" + d, (1.0, 2.0), (4.2, 1.8), .5, SKIN, 0, x)
        put("ln" + d, (3.2 * x, 3.4), (.25, 1.3), .3, SKIND, 14 * x)
        put("ea" + d, (.4, 6.2), (1.1, 1.7), 1.1, SKIN, 0, x)
        put("sb" + d, (2.3, 7.2), (.7, 2.2), .6, HAIR, 0, x)
        put("si" + d, (-2.6, 8.6), (3.0, 3.4), .7, HAIR, 0, x)
        put("sj" + d, (2.6, 10.6), (3.0, 1.7), .7, HAIR, 0, x)
    for i, (x, y, h, z) in enumerate(((4.4, 10.4, 1.9, 6), (3.0, 9.8, 2.5, -4), (1.2, 11.2, 1.1, 3), (-.8, 11.0, 1.3, -3), (-2.6, 9.9, 2.3, 5), (-4.4, 10.8, 1.5, -5))):
        put(f"fr{i}", (x, y), (.75, h), .9, HAIR, z)
    s.box("h0", at((0, 12.7, .2)), (5.4, .8, 6.0), HAIR, q)
    s.box("h1", at((0, 13.6, .6)), (4.2, .4, 4.8), HAIR, q)
    put("hb", (0, 8.0), (5.3, 5.0), 1.2, HAIR, 0, 2)
    # wet ponytail
    sw = {"atk": -26, "atk_wind": 10, "a": 5, "b": -3}.get(P["k"], 0)
    a = at((0, 5.6, 7.2))
    r = q @ rot(x=24 + sw)
    s.box("p0", a, (1.2, 1.0, 1.0), RUBBER, r)
    s.box("p1", a + r @ V3(0, -2.4, .3), (1.5, 2.0, 1.1), HAIR, r)
    r2 = q @ rot(x=10 + sw * .6)
    s.box("p2", a + r @ V3(0, -4.2, .3) + r2 @ V3(0, -1.6, 0), (1.1, 2.0, .9), HAIR, r2)
    s.box("p3", a + r @ V3(0, -4.2, .3) + r2 @ V3(.3, -4.1, 0), (.5, .9, .5), HAIR, r2)


def limbs(s, P):
    for x, d in SIDE:
        e, h, S = P["E" + d], P["H" + d], P["S" + d]
        u, a = nrm(e - S), nrm(h - e)
        s.beam("au" + d, S, e, 3.3, 3.6, SKIN, over=.9, soft="arm")
        s.box("sh" + d, S + P["R"] @ V3(.2 * x, 0, 0), (3.4, 3.2, 3.9), SKIN, P["R"] @ rot(z=-10 * x), soft="arm")
        s.beam("bi" + d, S + u * 3.6, S + u * 8.2, 3.5, 3.85, SKIN, over=0, soft="arm")
        s.beam("al" + d, e, e + a * 6.2, 3.1, 3.3, SKIN, over=1.6, soft="arm")
        s.beam("am" + d, e + a * 5.4, h, 2.7, 2.9, SKIN, over=0, soft="arm")
        if d == "r" or P["p2"] or P["k"] == "roll":
            fist(s, P, d, SKIN, 2.5, SKIND)
        else:
            palm(s, P, d, SKIN, 2.4, 20, spread=5)
        leg(s, P, d, JEAN, BOOT, (3.6, 3.9), (3.1, 3.3))
        kn, an, jo = P["K" + d], P["A" + d], P["J" + d]
        c = nrm(an - kn)
        f = nrm(np.cross(V3(1, 0, 0), c)) * (1 if np.cross(V3(1, 0, 0), c)[2] < 0 else -1)
        s.box("kp" + d, kn + f * 3.4 + V3(0, 1.0, 0), (2.8, 1.8, .6), JEAN, look(-f))
        s.beam("cf" + d, kn + c * 2.2, kn + c * 4.8, 4.0, 4.3, RUBBER, over=.2)
        bf, q = boot(s, P, d, BOOT, RUBBER, 3.5, 5.6, 2.1, -1.9)
        s.box("bg" + d, bf((0, .6, -.6)), (3.5, 1.0, 4.0), BOOT, q)


# ---------------------------------------------------------------------------------------------------- five blocks of chain
def sag(a, b, drop, n):
    a, b = V3(*a), V3(*b)
    return [a + (b - a) * t + V3(0, -4 * drop * t * (1 - t), 0) for t in np.linspace(0, 1, n)]


def links(s, n, pts, k=.42):
    """Resamples the line so that every link is the same length."""
    pts = [V3(*p) for p in pts]
    L = [0]
    for i in range(1, len(pts)):
        L.append(L[-1] + np.linalg.norm(pts[i] - pts[i - 1]))
    m = max(1, round(L[-1] / 2.7))
    t = np.linspace(0, L[-1], m + 1)
    s.chain(n, [V3(*(np.interp(v, L, [p[j] for p in pts]) for j in range(3))) for v in t], CHAIN, k)


def hook(s, at_, d, up=(0, 0, 1)):
    q = axes(-nrm(d), up)
    b = lambda n, c, hs, r=E3: s.box("ho" + n, at_ + q @ V3(*c), hs, STEEL, q @ r)  # noqa: E731
    b("a", (0, -.9, 0), (.75, 1.1, .75))
    b("b", (0, -3.2, 0), (.65, 1.7, .8))
    for i, (z, y, a) in enumerate(((-.5, -5.4, 24), (-2.0, -7.0, 62), (-4.0, -7.2, 104), (-5.6, -6.0, 146), (-6.1, -4.2, 176))):
        b(f"c{i}", (0, y, z), (.65 - .04 * i, 1.35, .8 - .06 * i), rot(x=a))
    b("d", (0, -2.9, -5.5), (.4, .8, .5), rot(x=20))


def anchor(s, at_, d, up=(0, 0, 1)):
    q = axes(-nrm(d), up)
    b = lambda n, c, hs, r=E3: s.box("an" + n, at_ + q @ V3(*c), hs, STEEL, q @ r)  # noqa: E731
    b("a", (0, -.8, 0), (.8, 1.0, .8))
    b("b", (0, -4.6, 0), (.85, 4.0, .85))
    b("c", (0, -2.8, 0), (.7, .7, 3.0))
    b("d", (0, -8.8, 0), (.9, 1.0, 1.4))
    for z in (-1, 1):
        b(f"e{z}", (0, -8.3, 2.6 * z), (.8, .8, 1.9), rot(x=-22 * z))
        b(f"f{z}", (0, -6.8, 5.0 * z), (.75, .75, 1.6), rot(x=-52 * z))
        b(f"g{z}", (0, -5.2, 5.4 * z), (.6, .7, 1.5), rot(x=-8 * z))
        b(f"h{z}", (0, -3.9, 6.1 * z), (.4, .8, .5))


def wound(s, P):
    """The middle of the chain, five turns round the left arm."""
    S, e, h = P["Sl"], P["El"], P["Hl"]
    u, a = nrm(e - S), nrm(h - e)
    for i, (o, ax, t, r) in enumerate(((S, u, 6.0, 4.1), (e, a, .6, 4.0), (e, a, 3.0, 3.7), (e, a, 5.3, 3.7), (e, a, 7.9, 3.3))):
        q = axes(-ax, P["R"] @ V3(0, 0, -1)) @ rot(z=(-9, 7, -6, 4, -5)[i], x=6 * (-1) ** i)
        c = o + ax * t
        n = 12
        pts = []
        for j in range(n + 1):                                           # hugs the square arm, corners and all
            ca, sa = math.cos(2 * math.pi * j / n), math.sin(2 * math.pi * j / n)
            f = r * (ca ** 6 + sa ** 6) ** (-1 / 6)
            pts.append(c + q @ V3(f * ca, .35 * math.sin(4 * math.pi * j / n), f * 1.06 * sa))
        s.chain(f"w{i}", pts, CHAIN, .38)
    c = h - a * 2.2 + P["R"] @ V3(-3.4, 0, 1.0)
    links(s, "wt", [c, c + V3(-.6, -3, 0), c + V3(-.2, -6.5, .3)], .38)


def chain(s, P):
    k, st, H = P["k"], P["st"], P["Hr"]
    d = P["Dr"]
    if not P["p2"]:
        wound(s, P)
    if k in ("", "a", "b", "cast", "roll"):
        if not P["p2"] or k in ("cast", "roll"):
            sw = 4 * st
            gy = 1.6
            hk = H + V3(-1.0, -9.5 if H[1] > 16 else -(H[1] - 9), -1.6 + sw)
            links(s, "a", [H + V3(-.4, -1.5, -.6), H + V3(-.9, -5, -1.2), hk])
            hook(s, hk, (0, -1, .05), (-1, 0, 0))
            an = V3(H[0] + 3.0, gy + 7.6, H[2] - .6 + 6 * st)
            links(s, "b", [H + V3(.8, -1.5, .4), (H + an) / 2 + V3(1.2, 0, .6), an])
            anchor(s, an, (.12, -1, -.1), (-1, 0, .3))
        else:                                                            # stretched between both hands, the ends swinging free on his right
            L = P["Hl"]
            links(s, "m", sag(L, H, 1.2, 7))
            sw = 3 * st
            a1, a2 = H + V3(17, 1.5 + sw, -8), H + V3(20, -7.5 - sw, -11)
            links(s, "a", sag(H + d, a1, 2.4, 7))
            hook(s, a1, (1, .15, -.3), (0, 1, 0))
            links(s, "b", sag(H + d * .5 + V3(0, -.6, 0), a2, 1.0, 7))
            anchor(s, a2, (1, -.3, -.5), (0, 1, .2))
            links(s, "t", [L + V3(-2, 0, 0), L + V3(-4.4, -2, 0), L + V3(-5, -9, .4)])
        return
    # swung: a loop overhead that opens into the throw
    c = V3(H[0] - 5, max(H[1] + 6, 60), H[2] + 2)
    if k == "atk_wind" or k == "atk_in":
        R = 21 if not P["p2"] else 19
        a0 = 200 if k == "atk_wind" else 60
        pts = [H + V3(0, 1.8, 0)]
        n = 15
        for i in range(n):
            t = math.radians(a0 - 19 * i)
            g = min(1, .35 + i / 5)
            pts.append(c + V3(R * g * math.cos(t), 2.0 * math.sin(t * 2) * g, R * .8 * g * math.sin(t)))
        links(s, "o", pts, .46)
        t = nrm(pts[-1] - pts[-2])
        anchor(s, pts[-1], t, (0, 1, 0))
        q = H + V3(-6.5, 7.5, -6)
        links(s, "h", [H + V3(0, 1.4, 0), q])
        hook(s, q, (-.6, .7, -.5), (0, 0, -1))
    else:
        f = V3(0, 0, -1) if not P["p2"] else nrm((-.35, 0, -1))
        e = H + f * 50 + V3(0, 3 - H[1] * .45, 0)
        links(s, "o", [H, H + f * 14 + V3(0, 2.4, 0), H + f * 30 + V3(0, 1.4, 0), e], .46)
        anchor(s, e, f + V3(0, -.25, 0), (1, 0, 0))
        if P["p2"]:
            L = P["Hl"]
            links(s, "m", sag(L, H, 2.0, 7))
        q = H + V3(3, -8, 4)
        links(s, "h", [H, H + V3(2, -3, 3), q])
        hook(s, q, (.1, -1, .2), (0, 0, -1))


PARTS = {f"{ID}_{n}_rm": d for n, d in (("body", body), ("head", face), ("limbs", limbs), ("chain", chain))}

if __name__ == "__main__":
    show(ID, F, PARTS, pose)
