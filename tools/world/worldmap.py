#!/usr/bin/env python3
"""RESONA world layout prototype + map renderer.

Reads plugin/src/main/resources/world/layout.yml (the single source of truth, docs/WORLD.md) and
 * evaluates the same macro fields the Java terrain generator uses (coast SDF, region power diagram with
   domain warp and transition belts, crater profile, rivers, lakes, region height shaping, site plateaus),
 * renders docs/world/world_map.png (annotated political map) and docs/world/world_relief.png (hillshade),
 * prints layout checks (sites on land and in their region, waystones near roads, road grades, region areas).

The Java port must reproduce these functions (gg.resona.zone.terrain); this file is the executable spec of
the *shapes*, not of block-level detail (surface rules, flora, structures live in Java/datapack).

Usage: python3 tools/world/worldmap.py [--res 4] [--out docs/world]
"""
from __future__ import annotations

import argparse
import math
import os
import sys

import numpy as np
import yaml
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
LAYOUT = os.path.join(ROOT, "plugin/src/main/resources/world/layout.yml")

# ----------------------------------------------------------------------------------------- noise


class Noise:
    """2D gradient (Perlin) noise, vectorised. Java: gg.resona.zone.terrain.Noise (same permutation algorithm)."""

    def __init__(self, seed: int):
        rng = np.random.default_rng(seed)
        p = np.arange(256)
        rng.shuffle(p)
        self.p = np.concatenate([p, p]).astype(np.int64)
        ang = rng.random(256) * 2 * math.pi
        self.gx, self.gy = np.cos(ang), np.sin(ang)

    def __call__(self, x, y):
        xi, yi = np.floor(x).astype(np.int64), np.floor(y).astype(np.int64)
        xf, yf = x - xi, y - yi
        xi &= 255
        yi &= 255
        p = self.p

        def grad(ix, iy, dx, dy):
            h = p[p[ix] + iy] & 255
            return self.gx[h] * dx + self.gy[h] * dy

        n00 = grad(xi, yi, xf, yf)
        n10 = grad(xi + 1, yi, xf - 1, yf)
        n01 = grad(xi, yi + 1, xf, yf - 1)
        n11 = grad(xi + 1, yi + 1, xf - 1, yf - 1)
        u = xf * xf * xf * (xf * (xf * 6 - 15) + 10)
        v = yf * yf * yf * (yf * (yf * 6 - 15) + 10)
        return (n00 * (1 - u) + n10 * u) * (1 - v) + (n01 * (1 - u) + n11 * u) * v  # ~[-0.7, 0.7]

    def fbm(self, x, z, scale, octaves=4, lac=2.0, gain=0.5):
        a, f, s, norm = 1.0, 1.0 / scale, 0.0, 0.0
        for o in range(octaves):
            s = s + a * self(x * f + o * 17.3, z * f - o * 31.7)
            norm += a
            a *= gain
            f *= lac
        return s / norm / 0.55  # ~[-1, 1]

    def ridged(self, x, z, scale, octaves=4):
        a, f, s, norm = 1.0, 1.0 / scale, 0.0, 0.0
        for o in range(octaves):
            n = 1 - np.abs(self(x * f + o * 7.1, z * f + o * 3.3)) / 0.7
            s = s + a * n * n
            norm += a
            a *= 0.5
            f *= 2.03
        return s / norm  # [0, 1]


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t


# ------------------------------------------------------------------------------------- geometry


def seg_dist(px, pz, ax, az, bx, bz):
    """Distance from points to segment AB and the segment parameter t."""
    dx, dz = bx - ax, bz - az
    l2 = dx * dx + dz * dz or 1e-9
    t = np.clip(((px - ax) * dx + (pz - az) * dz) / l2, 0, 1)
    qx, qz = ax + t * dx, az + t * dz
    return np.hypot(px - qx, pz - qz), t


def polyline_dist(px, pz, pts):
    """Distance to a polyline and arc-length position (blocks from the first point) of the closest point."""
    best = np.full(px.shape, 1e18)
    pos = np.zeros(px.shape)
    acc = 0.0
    for (ax, az), (bx, bz) in zip(pts[:-1], pts[1:]):
        d, t = seg_dist(px, pz, ax, az, bx, bz)
        L = math.hypot(bx - ax, bz - az)
        m = d < best
        best = np.where(m, d, best)
        pos = np.where(m, acc + t * L, pos)
        acc += L
    return best, pos, acc


def polygon_sdf(px, pz, pts):
    """Signed distance to a closed polygon: positive inside."""
    n = len(pts)
    d = np.full(px.shape, 1e18)
    inside = np.zeros(px.shape, dtype=bool)
    for i in range(n):
        ax, az = pts[i]
        bx, bz = pts[(i + 1) % n]
        dd, _ = seg_dist(px, pz, ax, az, bx, bz)
        d = np.minimum(d, dd)
        cond = ((az > pz) != (bz > pz)) & (px < (bx - ax) * (pz - az) / ((bz - az) or 1e-9) + ax)
        inside ^= cond
    return np.where(inside, d, -d)


def catmull(pts, step=12.0):
    """Smooth a polyline (centripetal-ish Catmull-Rom) — Java uses the same subdivision for roads and rivers."""
    if len(pts) < 3:
        return pts
    p = [pts[0]] + list(pts) + [pts[-1]]
    out = []
    for i in range(1, len(p) - 2):
        p0, p1, p2, p3 = map(np.array, (p[i - 1], p[i], p[i + 1], p[i + 2]))
        L = np.linalg.norm(p2 - p1)
        n = max(2, int(L / step))
        for k in range(n):
            t = k / n
            t2, t3 = t * t, t * t * t
            q = 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3)
            out.append((float(q[0]), float(q[1])))
    out.append(tuple(pts[-1]))
    return out


# ------------------------------------------------------------------------------------- the world


class World:
    def __init__(self, layout, res):
        self.L = layout
        self.res = res
        (x0, z0), (x1, z1) = layout["bounds"]["min"], layout["bounds"]["max"]
        self.x0, self.z0 = x0, z0
        xs = np.arange(x0, x1, res, dtype=np.float64) + res / 2
        zs = np.arange(z0, z1, res, dtype=np.float64) + res / 2
        self.X, self.Z = np.meshgrid(xs, zs)
        seed = layout["seed"]
        self.n_warp = Noise(seed)
        self.n_warp2 = Noise(seed + 1)
        self.n_terrain = Noise(seed + 7)
        self.n_detail = Noise(seed + 13)
        self.sea = layout["sea_level"]
        self.order = list(layout["regions"].keys())

    # --- coast
    def coast(self):
        c = self.L["coast"]
        w = c["warp"]
        X, Z = self.X, self.Z
        wx = X + w["amplitude"] * self.n_warp.fbm(X, Z, w["scale"], 3) + w["detail_amplitude"] * self.n_warp(X / w["detail_scale"], Z / w["detail_scale"]) / 0.7
        wz = Z + w["amplitude"] * self.n_warp2.fbm(X, Z, w["scale"], 3) + w["detail_amplitude"] * self.n_warp2(X / w["detail_scale"], Z / w["detail_scale"]) / 0.7
        sdf = polygon_sdf(wx, wz, c["points"])
        for isl in c.get("islands", []):
            (ix, iz), (rx, rz) = isl["at"], isl["radius"]
            k = 1 + 0.18 * self.n_detail.fbm(X, Z, max(rx, rz) * 0.8, 2)
            e = np.sqrt(((X - ix) / rx) ** 2 + ((Z - iz) / rz) ** 2) / k
            sdf = np.maximum(sdf, (1 - e) * min(rx, rz))
        self.coast_sdf = sdf
        return sdf

    # --- regions
    def regions(self):
        X, Z = self.X, self.Z
        wx = X + 70 * self.n_warp.fbm(X + 900, Z - 400, 420, 3) + 18 * self.n_warp(X / 90, Z / 90) / 0.7
        wz = Z + 70 * self.n_warp2.fbm(X - 300, Z + 700, 420, 3) + 18 * self.n_warp2(X / 90, Z / 90) / 0.7
        dists = []
        base_d = []
        for rid in self.order:
            r = self.L["regions"][rid]
            if not r.get("seeds"):
                dists.append(np.full(X.shape, 1e9))
                base_d.append(np.full(X.shape, 1e9))
                continue
            d = np.full(X.shape, 1e18)
            for sx, sz, sw in r["seeds"]:
                d = np.minimum(d, np.hypot(wx - sx, wz - sz) - sw)
            base_d.append(d.copy())
            for sp in r.get("spines", []):
                pd, _, _ = polyline_dist(wx, wz, sp["points"])
                d = np.minimum(d, pd - sp["weight"])
            if "max_radius" in r:
                near = np.zeros(X.shape, dtype=bool)
                for sx, sz, _ in r["seeds"]:
                    near |= np.hypot(X - sx, Z - sz) <= r["max_radius"]
                d = np.where(near, d, 1e9)
                base_d[-1] = np.where(near, base_d[-1], 1e9)
            dists.append(d)
        D = np.stack(dists)
        idx = np.argsort(D, axis=0)
        first, second = idx[0], idx[1]
        d1 = np.take_along_axis(D, first[None], 0)[0]
        d2 = np.take_along_axis(D, second[None], 0)[0]
        self.reg_dist = D
        self.blend_dist = np.stack(base_d)  # heights blend without spines: canyons are carved, not blended
        self.region = first.copy()
        self.region2 = second
        self.border = d2 - d1  # 0 on the border, grows inward
        # spines with `claim` own a fixed half-width corridor outright (canyons, river valleys)
        for i, rid in enumerate(self.order):
            for sp in self.L["regions"][rid].get("spines", []):
                if "claim" in sp:  # unwarped: the claim must match the carved canyon exactly
                    pd, _, _ = polyline_dist(X, Z, sp["points"])
                    self.region = np.where(pd < sp["claim"], i, self.region)
        # crater override
        cr = self.L["crater"]
        cx, cz = cr["center"]
        cw = cr["warp"]
        rr = np.hypot(X - cx + cw["amplitude"] * self.n_warp.fbm(X, Z, cw["scale"], 2), Z - cz + cw["amplitude"] * self.n_warp2.fbm(X, Z, cw["scale"], 2))
        self.crater_r = rr
        deep = self.order.index("hollow_deep")
        self.region = np.where(rr <= cr.get("claim_radius", cr["crest_radius"]), deep, self.region)
        return self.region

    # --- heights
    def region_height(self, rid):
        X, Z, n, nd = self.X, self.Z, self.n_terrain, self.n_detail
        s = self.sea
        if rid == "lumen_harbor":
            return np.full(X.shape, 66.0) + 1.5 * nd.fbm(X, Z, 40, 2)
        if rid == "whispering_fields":
            swell = 9 * n.fbm(X, Z, 300, 4) + 4 * np.sin((X * 0.62 + Z * 0.78) / 70 + 2.2 * n.fbm(X, Z, 260, 2))
            north = smoothstep(-300, -760, Z) * 26  # Toll Ridge highlands rising to the rim
            return 71 + swell + north + 1.2 * nd.fbm(X, Z, 24, 2)
        if rid == "rustwood":
            hills = 15 * n.fbm(X + 500, Z, 220, 5) + 20 * n.ridged(X, Z - 300, 380, 4)
            return 74 + hills + 1.5 * nd.fbm(X, Z, 18, 2)
        if rid == "glass_dunes":
            theta = math.radians(28)  # prevailing wind from the WSW: crests run NNW-SSE
            u = (X * math.cos(theta) + Z * math.sin(theta)) / 64 + 1.6 * n.fbm(X, Z, 380, 3)
            ph = u - np.floor(u)
            profile = np.where(ph < 0.72, ph / 0.72, (1 - ph) / 0.28)  # gentle windward, steep lee
            dunes = 13 * profile ** 1.6 * smoothstep(-0.2, 0.4, n.fbm(X - 2000, Z, 500, 2))
            mesa_mask = smoothstep(0.25, 0.45, n.fbm(X + 3000, Z - 1000, 420, 3)) * smoothstep(-700, -1100, Z)
            terr = np.floor((26 + 30 * n.fbm(X, Z, 160, 3)) / 9) * 9
            h = 72 + dunes + 5 * n.fbm(X, Z, 260, 3)
            return np.maximum(h, lerp(h, 78 + terr, mesa_mask))
        if rid == "hushed_tundra":
            m = n.ridged(X - 1000, Z + 800, 520, 5)
            peaks = 130 * smoothstep(0.35, 0.95, m) * smoothstep(-1700, -2150, Z)
            return 96 + 14 * n.fbm(X, Z, 260, 4) + peaks
        if rid == "ashen_mire":
            return s + 0.6 + 3.6 * n.fbm(X, Z, 110, 4) + 1.2 * nd.fbm(X, Z, 20, 2)
        return np.full(X.shape, 70.0)

    def heights(self):
        X, Z = self.X, self.Z
        H = np.zeros(X.shape)
        W = np.zeros(X.shape)
        # soft blend over belts: weight = exp(-(d - dmin) / tau)
        dmin = self.blend_dist.min(axis=0)
        for i, rid in enumerate(self.order):
            r = self.L["regions"][rid]
            if not r.get("seeds"):
                continue
            tau = r.get("belt", 70) / 3.0
            w = np.exp(-(self.blend_dist[i] - dmin) / tau)
            w = np.where(w < 1e-4, 0, w)
            if w.max() == 0:
                continue
            H += w * self.region_height(rid)
            W += w
        H /= np.maximum(W, 1e-9)
        self.blend_w = None
        cols = np.zeros(X.shape + (3,))
        for i, rid in enumerate(self.order):
            r = self.L["regions"][rid]
            if not r.get("seeds"):
                continue
            w = np.exp(-(self.blend_dist[i] - dmin) / (r.get("belt", 70) / 3.0))
            cols += w[..., None] * np.array(REGION_COLORS.get(rid, (150, 150, 150)), dtype=float)
        self.soft_rgb = cols / np.maximum(W, 1e-9)[..., None]
        # crater
        cr = self.L["crater"]
        rr = self.crater_r
        ang = (np.degrees(np.arctan2(Z - cr["center"][1], X - cr["center"][0])) + 360) % 360
        low = cr["low_side"]
        da = np.abs((ang - low["angle"] + 180) % 360 - 180)
        notch = smoothstep(low["width"], 0, da)
        crest = lerp(cr["crest_y"] + 12 * self.n_terrain.fbm(X, Z, 120, 3), low["crest_y"], notch)
        floor = cr["floor_y"] + 6 * self.n_terrain.fbm(X, Z, 90, 3)
        fr, wr, kr, orr = cr["floor_radius"], cr["wall_radius"], cr["crest_radius"], cr["outer_radius"]
        t = np.clip((rr - fr) / (wr - fr), 0, 1)
        wall = floor + (crest - 10 - floor) * t ** 1.35
        # terraces: snap the wall to ledges with short risers
        for ly in cr["ledges"]:
            band = smoothstep(ly - 3, ly + 1, wall) * (1 - smoothstep(ly + 8, ly + 14, wall))
            wall = lerp(wall, np.minimum(wall, ly + 1.0), band * 0.85)
        prof = np.where(rr < fr, floor, np.where(rr < wr, wall, lerp(crest - 10, crest, smoothstep(wr, kr, rr))))
        outer = lerp(crest, H, smoothstep(kr, orr, rr))
        prof = np.where(rr < kr, prof, outer)
        H = np.where(rr < orr, np.where(rr < kr, prof, np.maximum(H, outer) * 0.5 + outer * 0.5), H)
        self.crater_mask = rr < kr
        # spine canyons (Ash Gorge): floor rises along the spine, walls are steep
        for rid in self.order:
            for sp in self.L["regions"][rid].get("spines", []):
                c = sp.get("carve")
                if not c:
                    continue
                pd, pos, total = polyline_dist(X, Z, sp["points"])
                hw = c["half_width"] * (1 + 0.25 * self.n_detail.fbm(X, Z, 80, 2))
                fl = lerp(c["floor"][0], c["floor"][1], pos / total) + 1.5 * self.n_detail.fbm(X, Z, 30, 2)
                wall = fl + (np.maximum(H, fl) - fl) * smoothstep(hw, hw + c["wall"], pd)
                H = np.where(pd < hw + c["wall"], np.minimum(H, wall), H)
        # coast
        s = self.coast_sdf
        sea = self.sea
        beach = sea + 1.5
        land = lerp(beach, H, smoothstep(2, 70, s))
        seabed = sea - 3 - np.minimum(34, -s * 0.11) + 2 * self.n_detail.fbm(X, Z, 60, 2)
        H = np.where(s > 0, land, np.minimum(seabed, sea - 1))
        # lakes
        for lk in self.L.get("lakes", []):
            (lx, lz), (rx, rz) = lk["at"], lk["radius"]
            e = np.sqrt(((X - lx) / rx) ** 2 + ((Z - lz) / rz) ** 2) * (1 + 0.12 * self.n_detail.fbm(X, Z, 50, 2))
            bed = lk["water_y"] - 2 - 5 * (1 - np.clip(e, 0, 1))
            H = np.where(e < 1.35, np.minimum(H, lerp(bed, np.maximum(H, lk["water_y"] + 1), smoothstep(0.85, 1.35, e))), H)
        # rivers (carved valleys, surface monotonic toward the mouth)
        self.river_mask = np.zeros(X.shape, dtype=bool)
        self.river_surf = np.full(X.shape, -1e9)
        for rv in self.L.get("rivers", []):
            pts = catmull(rv["points"], 10)
            d, pos, total = polyline_dist(X, Z, pts)
            w0, w1 = rv["width"]
            width = lerp(w0, w1, pos / total)
            # water surface: from source height down to sea, eased
            src = float(self.sample(H, *rv["points"][0]))
            surf = sea + (max(src - 4, sea) - sea) * (1 - pos / total) ** 1.4
            bank = 14 + width
            if "gorge" in rv:
                bank = bank * 0.45
            carved = lerp(surf - 2.5, np.maximum(H, surf + 1), smoothstep(width / 2, width / 2 + bank, d))
            near = d < width / 2 + bank
            H = np.where(near, np.minimum(H, carved), H)
            inside = d < width / 2
            self.river_surf = np.where(inside, np.maximum(self.river_surf, surf), self.river_surf)
            self.river_mask |= inside
        # sites: plateaus
        for st in self.L["sites"]:
            mode = st.get("plateau", "auto")
            if mode in ("none", "island", "water", "spire", "ledge", "knoll", "spur", "crag"):
                continue
            sx, sz = st["at"]
            r = st["radius"]
            y = st.get("y") if mode == "fixed" else float(np.median(H[np.hypot(X - sx, Z - sz) < r]))
            # organic plateau: radius wobbles with noise, edge blends over 24 blocks
            d = np.hypot(X - sx, Z - sz) * (1 + 0.22 * self.n_detail.fbm(X + sx, Z + sz, max(18, r * 0.7), 2))
            H = np.where(d < r + 24, lerp(y, H, smoothstep(r * 0.8, r + 24, d)), H)
            st["_y"] = y
        self.H = H
        WL = np.where(self.crater_mask, -1e9, float(sea))
        for lk in self.L.get("lakes", []):
            (lx, lz), (rx, rz) = lk["at"], lk["radius"]
            e = np.sqrt(((X - lx) / rx) ** 2 + ((Z - lz) / rz) ** 2) * (1 + 0.12 * self.n_detail.fbm(X, Z, 50, 2))
            WL = np.where(e < 1.0, lk["water_y"], WL)
        WL = np.where(self.river_mask, np.maximum(WL, self.river_surf), WL)
        self.WL = WL
        self.wet = H < WL
        return H

    def sample(self, A, x, z):
        i = int((z - self.z0) / self.res)
        j = int((x - self.x0) / self.res)
        i = min(max(i, 0), A.shape[0] - 1)
        j = min(max(j, 0), A.shape[1] - 1)
        return A[i, j]

    def px(self, x, z):
        return (x - self.x0) / self.res, (z - self.z0) / self.res


# ------------------------------------------------------------------------------------- rendering

REGION_COLORS = {
    "lumen_harbor": (226, 205, 150),
    "whispering_fields": (152, 190, 92),
    "rustwood": (190, 104, 52),
    "glass_dunes": (228, 204, 140),
    "hushed_tundra": (214, 228, 240),
    "ashen_mire": (110, 112, 96),
    "hollow_deep": (84, 64, 118),
    "fallen_belfry": (222, 150, 110),
}
REGION_LABEL = {
    "lumen_harbor": "LUMEN HARBOR",
    "whispering_fields": "WHISPERING FIELDS  1-12",
    "rustwood": "RUSTWOOD  12-25",
    "glass_dunes": "GLASS DUNES  25-40",
    "hushed_tundra": "HUSHED TUNDRA  40-55",
    "ashen_mire": "ASHEN MIRE  55-70",
    "hollow_deep": "HOLLOW DEEP  70-85",
    "fallen_belfry": "FALLEN BELFRY  85-100 (sky)",
}
KIND_STYLE = {  # marker shape, fill
    "town": ("square", (255, 240, 200)),
    "statue": ("star", (255, 215, 80)),
    "landmark": ("diamond", (240, 240, 240)),
    "overlook": ("diamond", (200, 240, 255)),
    "arena": ("skull", (230, 60, 60)),
    "rift": ("ring", (170, 90, 230)),
    "camp": ("square", (255, 240, 200)),
}


def font(size, bold=False):
    path = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.load_default()


def hillshade(H, res, az=315, alt=40, z=2.2):
    gy, gx = np.gradient(H * z, res)
    slope = np.pi / 2 - np.arctan(np.hypot(gx, gy))
    aspect = np.arctan2(-gx, gy)
    a, al = np.radians(az), np.radians(alt)
    sh = np.sin(al) * np.sin(slope) + np.cos(al) * np.cos(slope) * np.cos(a - aspect)
    return np.clip(sh, 0, 1)


def render(w: World, out_dir: str):
    H = w.H
    sea = w.sea
    land = ~w.wet
    shade = hillshade(H, w.res)
    reg = w.region
    rgb = w.soft_rgb.copy()
    for i, rid in enumerate(w.order):  # hard-owned areas (crater, canyon) keep their own colour
        if rid in ("hollow_deep",) or w.L["regions"][rid].get("spines"):
            m = (reg == i) & (w.crater_mask if rid == "hollow_deep" else (reg == i))
            if rid != "hollow_deep":
                m &= w.blend_dist[i] > w.reg_dist[i] + 1
            rgb[m] = np.array(REGION_COLORS[rid], dtype=float)
    # height tint
    alt = np.clip((H - sea) / 160, 0, 1)[..., None]
    rgb = rgb * (0.82 + 0.35 * alt)
    # snow on tundra peaks
    snow = (H > 170)[..., None]
    rgb = np.where(snow, rgb * 0.3 + 0.7 * 255, rgb)
    # crater darkness (before shading)
    cm = w.crater_mask
    rgb[cm] = rgb[cm] * np.clip((H[cm] + 60) / 210, 0.22, 1)[..., None]
    # water
    depth = np.clip((w.WL - H) / 34, 0, 1)[..., None]
    sea_col = np.array([86, 140, 186]) * (1 - depth) + np.array([28, 52, 96]) * depth
    rgb = np.where(land[..., None], rgb * (0.45 + 0.75 * shade[..., None]), sea_col)
    frozen = np.zeros(H.shape, dtype=bool)
    for lk in w.L.get("lakes", []):
        if lk.get("frozen"):
            (lx, lz), (rx, rz) = lk["at"], lk["radius"]
            frozen |= (np.sqrt(((w.X - lx) / rx) ** 2 + ((w.Z - lz) / rz) ** 2) < 1.0) & w.wet
    rgb[frozen] = [190, 214, 236]
    relief = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8))
    relief.save(os.path.join(out_dir, "world_relief.png"))

    # political overlay
    img = relief.copy().convert("RGBA")
    ov = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    # region borders
    edge = np.zeros(reg.shape, dtype=bool)
    edge[:, 1:] |= reg[:, 1:] != reg[:, :-1]
    edge[1:, :] |= reg[1:, :] != reg[:-1, :]
    edge &= land | (w.coast_sdf > -60)
    ys, xs = np.nonzero(edge)
    for y, x in zip(ys[::1], xs[::1]):
        ov.putpixel((int(x), int(y)), (30, 20, 16, 150))
    # sky islands
    for isl in w.L["sky_islands"]["islands"]:
        x, z = w.px(*isl["at"])
        r = isl["radius"] / w.res
        d.ellipse([x - r, z - r * 0.8, x + r, z + r * 0.8], fill=(250, 200, 170, 200), outline=(120, 50, 40, 255), width=2)
    for a, b in zip(w.L["sky_islands"]["islands"][:-1], w.L["sky_islands"]["islands"][1:]):
        if b.get("role") == "hidden":
            continue
        d.line([w.px(*a["at"]), w.px(*b["at"])], fill=(120, 50, 40, 160), width=1)
    # roads
    for rd in w.L["roads"]:
        pts = [w.px(x, z) for x, z in catmull(rd["points"], 8)]
        wid = {"highway": 4, "road": 3, "trail": 2}[rd["class"]]
        d.line(pts, fill=(60, 40, 25, 230), width=wid + 2)
        d.line(pts, fill=(236, 214, 170, 255) if rd["class"] != "trail" else (210, 190, 150, 255), width=wid)
    # rivers
    for rv in w.L["rivers"]:
        pts = [w.px(x, z) for x, z in catmull(rv["points"], 8)]
        d.line(pts, fill=(70, 130, 200, 255), width=3)
    img = Image.alpha_composite(img, ov)
    d = ImageDraw.Draw(img)
    f_small, f_med, f_big = font(11), font(13, True), font(17, True)
    for st in w.L["sites"]:
        x, z = w.px(*st["at"])
        shape, fill = KIND_STYLE.get(st["kind"], ("diamond", (255, 255, 255)))
        r = 7 if st["kind"] in ("town", "statue") else 5
        if shape == "square":
            d.rectangle([x - r, z - r, x + r, z + r], fill=fill, outline=(20, 15, 10), width=2)
        elif shape == "star":
            pts = []
            for k in range(10):
                a = -math.pi / 2 + k * math.pi / 5
                rr = r + 3 if k % 2 == 0 else r / 2.2
                pts.append((x + rr * math.cos(a), z + rr * math.sin(a)))
            d.polygon(pts, fill=fill, outline=(20, 15, 10))
        elif shape == "skull":
            d.polygon([(x, z - r), (x + r, z), (x, z + r), (x - r, z)], fill=fill, outline=(20, 15, 10))
            d.line([(x - r + 2, z), (x + r - 2, z)], fill=(20, 15, 10), width=1)
        elif shape == "ring":
            d.ellipse([x - r, z - r, x + r, z + r], outline=fill, width=3)
        else:
            d.polygon([(x, z - r), (x + r * 0.8, z), (x, z + r), (x - r * 0.8, z)], fill=fill, outline=(20, 15, 10))
        if st["kind"] in ("town", "statue", "arena"):
            label = st["id"].replace("_", " ")
            d.text((x + r + 3, z - 7), label, font=f_small, fill=(20, 15, 10), stroke_width=2, stroke_fill=(250, 245, 230))
    for ws in w.L["waystones"]:
        x, z = w.px(*ws["at"])
        d.polygon([(x, z - 6), (x + 4, z + 4), (x - 4, z + 4)], fill=(80, 230, 230), outline=(10, 40, 50))
    # region labels at centroid of each region (land part)
    LABEL_AT = {"ashen_mire": (-1230, -420), "whispering_fields": (170, -170), "rustwood": (-830, -1330),
                "glass_dunes": (1080, -640), "hushed_tundra": (-80, -1830), "hollow_deep": (150, -1330),
                "fallen_belfry": (1080, -2230), "lumen_harbor": (40, 30)}
    for i, rid in enumerate(w.order):
        m = (reg == i) & land
        if rid in LABEL_AT:
            cx, cz = w.px(*LABEL_AT[rid])
        elif not m.any():
            continue
        else:
            ys, xs = np.nonzero(m)
            cx, cz = xs.mean(), ys.mean()
        d.text((cx, cz), REGION_LABEL[rid], font=f_big if rid != "lumen_harbor" else f_med, fill=(250, 245, 235),
               stroke_width=3, stroke_fill=(30, 20, 15), anchor="mm")
    # grid + scale + compass + legend
    W, Hh = img.size
    for gx in range(-2000, 2500, 500):
        x, _ = w.px(gx, 0)
        d.line([(x, 0), (x, 8)], fill=(20, 20, 20), width=1)
        d.text((x + 2, 9), str(gx), font=f_small, fill=(20, 20, 20))
    for gz in range(-2500, 501, 500):
        _, z = w.px(0, gz)
        d.line([(0, z), (8, z)], fill=(20, 20, 20), width=1)
        d.text((10, z - 6), str(gz), font=f_small, fill=(20, 20, 20))
    sx0, sy0 = 30, Hh - 40
    d.rectangle([sx0, sy0, sx0 + 500 / w.res, sy0 + 6], fill=(20, 20, 20))
    d.text((sx0, sy0 - 16), "500 blocks", font=f_small, fill=(20, 20, 20), stroke_width=2, stroke_fill=(255, 255, 255))
    d.text((W - 40, 30), "N", font=f_big, fill=(20, 20, 20), stroke_width=2, stroke_fill=(255, 255, 255), anchor="mm")
    d.polygon([(W - 40, 44), (W - 46, 62), (W - 40, 57), (W - 34, 62)], fill=(20, 20, 20))
    leg = [("square", "town (quest/vendor/trainer)"), ("star", "mascot statue"), ("diamond", "landmark / POI"),
           ("skull", "boss arena"), ("ring", "rift scar"), ("tri", "waystone")]
    lx, ly = W - 250, Hh - 135
    d.rectangle([lx - 10, ly - 10, W - 10, Hh - 10], fill=(250, 245, 230, 230), outline=(40, 30, 20))
    for k, (shape, text) in enumerate(leg):
        y = ly + k * 19 + 6
        if shape == "tri":
            d.polygon([(lx + 6, y - 6), (lx + 10, y + 4), (lx + 2, y + 4)], fill=(80, 230, 230), outline=(10, 40, 50))
        elif shape == "star":
            d.text((lx, y - 8), "*", font=f_big, fill=(200, 150, 0))
        elif shape == "skull":
            d.polygon([(lx + 6, y - 5), (lx + 11, y), (lx + 6, y + 5), (lx + 1, y)], fill=(230, 60, 60))
        elif shape == "ring":
            d.ellipse([lx + 1, y - 5, lx + 11, y + 5], outline=(170, 90, 230), width=2)
        elif shape == "square":
            d.rectangle([lx + 1, y - 5, lx + 11, y + 5], fill=(255, 240, 200), outline=(20, 15, 10))
        else:
            d.polygon([(lx + 6, y - 5), (lx + 10, y), (lx + 6, y + 5), (lx + 2, y)], fill=(240, 240, 240), outline=(20, 15, 10))
        d.text((lx + 18, y - 7), text, font=f_small, fill=(20, 15, 10))
    d.text((W // 2, Hh - 18), f"RESONA world layout v{w.L['version']} — 1 px = {w.res} blocks, x east / z south",
           font=f_small, fill=(20, 20, 20), stroke_width=2, stroke_fill=(255, 255, 255), anchor="mm")
    img.convert("RGB").save(os.path.join(out_dir, "world_map.png"))


# ------------------------------------------------------------------------------------- checks


def checks(w: World):
    problems = []
    land = ~w.wet
    sky = w.L["sky_islands"]["islands"]
    for st in w.L["sites"]:
        x, z = st["at"]
        rid = w.order[int(w.sample(w.region, x, z))]
        on_land = bool(w.sample(land, x, z)) or st.get("plateau") in ("water",) or st.get("water_ok")
        if st["region"] == "fallen_belfry":
            rid = "fallen_belfry"
            on_land = any(math.hypot(x - i["at"][0], z - i["at"][1]) < i["radius"] * 0.8 for i in sky)
        if rid != st["region"]:
            problems.append(f"site {st['id']}: in {rid}, expected {st['region']}")
        if not on_land:
            problems.append(f"site {st['id']}: in water (y {w.sample(w.H, x, z):.0f})")
    for ws in w.L["waystones"]:
        x, z = ws["at"]
        rid = w.order[int(w.sample(w.region, x, z))]
        if ws["region"] != "fallen_belfry" and rid != ws["region"]:
            problems.append(f"waystone {ws['id']}: in {rid}, expected {ws['region']}")
        best = 1e9
        for rd in w.L["roads"]:
            for (ax, az), (bx, bz) in zip(rd["points"][:-1], rd["points"][1:]):
                dd, _ = seg_dist(np.array(x, float), np.array(z, float), ax, az, bx, bz)
                best = min(best, float(dd))
        if best > 60 and ws["region"] not in ("fallen_belfry", "lumen_harbor"):
            problems.append(f"waystone {ws['id']}: {best:.0f} blocks from the nearest road")
    print("== region land area (blocks^2) and height range")
    for i, rid in enumerate(w.order):
        m = (w.region == i) & land
        if m.any():
            print(f"  {rid:18s} {m.sum() * w.res * w.res / 1e6:5.2f} M   y {w.H[m].min():6.1f} .. {w.H[m].max():6.1f}")
    print("== road grades (max rise per 8 blocks along the smoothed line)")
    for rd in w.L["roads"]:
        pts = catmull(rd["points"], 8)
        hs = [float(w.sample(w.H, x, z)) for x, z in pts]
        wet = sum(1 for h in hs if h <= w.sea)
        steep = max(abs(a - b) for a, b in zip(hs[:-1], hs[1:]))
        print(f"  {rd['id']:18s} len {sum(math.hypot(b[0]-a[0], b[1]-a[1]) for a, b in zip(pts[:-1], pts[1:])):6.0f}  max dY/8 {steep:5.1f}  water samples {wet}")
    # reachability: 4-connected walk over land where |dY| per cell <= 1 block/block (+1 for a jump), roads always walk
    road = np.zeros(w.H.shape, dtype=bool)
    for rd in w.L["roads"]:
        dd, _, _ = polyline_dist(w.X, w.Z, catmull(rd["points"], 8))
        road |= dd < 4
    walk = land | road
    lim = 1.25 * w.res
    H = w.H
    seen = np.zeros(H.shape, dtype=bool)
    sy, sx = int((0 - w.z0) / w.res), int((0 - w.x0) / w.res)
    from collections import deque
    q = deque([(sy, sx)])
    seen[sy, sx] = True
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < H.shape[0] and 0 <= nx < H.shape[1] and not seen[ny, nx] and walk[ny, nx]:
                if road[ny, nx] and road[y, x] or abs(H[ny, nx] - H[y, x]) <= lim:
                    seen[ny, nx] = True
                    q.append((ny, nx))
    print("== reachable on foot from the hub (share of each region's land)")
    for i, rid in enumerate(w.order):
        m = (w.region == i) & land
        if m.any():
            print(f"  {rid:18s} {100 * (seen & m).sum() / m.sum():5.1f} %")
    for ws in w.L["waystones"]:
        if ws["region"] == "fallen_belfry" or ws["region"] == "lumen_harbor":
            continue
        x, z = ws["at"]
        i, j = int((z - w.z0) / w.res), int((x - w.x0) / w.res)
        ok = seen[max(i - 2, 0):i + 3, max(j - 2, 0):j + 3].any()
        if not ok:
            problems.append(f"waystone {ws['id']}: not reachable on foot from the hub")
    w.reach = seen
    print("== problems" if problems else "== no layout problems")
    for p in problems:
        print("  " + p)
    return problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--res", type=int, default=4)
    ap.add_argument("--out", default=os.path.join(ROOT, "docs/world"))
    a = ap.parse_args()
    with open(LAYOUT, encoding="utf-8") as fh:
        layout = yaml.safe_load(fh)
    w = World(layout, a.res)
    w.coast()
    w.regions()
    w.heights()
    os.makedirs(a.out, exist_ok=True)
    render(w, a.out)
    probs = checks(w)
    sys.exit(1 if probs else 0)


if __name__ == "__main__":
    main()
