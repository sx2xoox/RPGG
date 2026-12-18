#!/usr/bin/env python3
"""Offline statue preview: render a planned block list from any camera, side by side with the concept drawing.

docs/world/statues/PLAN.md §2. Reads the same dump as tools/world/planview.py (written by the PlanDump dev test:
"B x y z MATERIAL state" cells, "T x z top water road rock" ground columns, "A name x y z yaw [pitch]" anchors) and draws
every visible block face with a perspective camera (or orthographic with --ortho), flat-shaded from the block's average
texture colour (client jar) with a fixed sun, optional night lighting from the plan's own light sources, so silhouette,
proportion and colour blocking can be compared with the drawing before any server run.

Camera (pick one):
  --orbit YAW PITCH DIST      look at the statue centre from DIST blocks; YAW is the compass bearing FROM the statue
                              TO the camera in docs/WORLD.md degrees (0 = east, 90 = south), PITCH > 0 = camera above
  --front OFFSET PITCH DIST   like --orbit, YAW = site facing + OFFSET (0 = straight in front of the statue's face)
  --anchor NAME               stand at a plan anchor (e.g. view1) and use its yaw/pitch, eye height 1.62
  --eye X Y Z --at X Y Z      explicit camera position and target
Options:
  --facing DEG                statue facing (default: read from "# facing" in the dump, else 0)
  --target X Y Z              orbit centre (default: centre of the plan's bounding box)
  --fov 70                    vertical field of view (Minecraft default 70)
  --size 720x960              output size (the concept panels are 768x1024, crop ratio 3:4)
  --night                     moonlit sky, block light from the plan's emissive blocks and LIGHT blocks
  --ortho                     orthographic projection (silhouette check), DIST sets the framing
  --compare concept.png       paste the drawing to the left of the render (same height)
  --grid                      draw 10-block height ticks at the target column (scale check)

    python3 tools/world/statueview.py build/plans/ram_knoll.txt --front 25 12 70 --compare docs/world/statues/concept_2_ram.png -o ram.png
    python3 tools/world/statueview.py build/plans/ram_knoll.txt --anchor view1 --night -o ram_v1_night.png
"""
from __future__ import annotations

import argparse
import math
import os
import sys
from collections import deque

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import planview  # noqa: E402  (parse, world, Tex, avg, kind, boxes)

EMIT = {  # block light of emissive blocks (state-dependent ones handled in light_of)
    "SEA_LANTERN": 15, "GLOWSTONE": 15, "SHROOMLIGHT": 15, "OCHRE_FROGLIGHT": 15, "VERDANT_FROGLIGHT": 15,
    "PEARLESCENT_FROGLIGHT": 15, "LANTERN": 15, "SOUL_LANTERN": 10, "END_ROD": 14, "TORCH": 14, "WALL_TORCH": 14,
    "SOUL_TORCH": 10, "SOUL_WALL_TORCH": 10, "COPPER_TORCH": 14, "COPPER_WALL_TORCH": 14, "CRYING_OBSIDIAN": 10,
    "MAGMA_BLOCK": 3, "GLOW_LICHEN": 7, "JACK_O_LANTERN": 15, "BEACON": 15, "LAVA": 15, "AMETHYST_CLUSTER": 5,
    "LARGE_AMETHYST_BUD": 4, "CONDUIT": 15, "SEA_PICKLE": 6, "FIRE": 15, "SOUL_FIRE": 10, "CAVE_VINES_PLANT": 0,
    "OCHRE": 15, "RESPAWN_ANCHOR": 0, "CREAKING_HEART": 0, "FIREFLY_BUSH": 2, "SCULK_SENSOR": 1, "BREWING_STAND": 1,
}
NIGHT_SKY = (16, 20, 38)
DAY_SKY = (150, 186, 236)
SUN = (0.45, 0.80, 0.38)   # direction toward the sun (x east, y up, z south), late morning from the south-east


class Tex(planview.Tex):
    """planview textures plus stand-ins for blocks whose model has no same-named texture."""

    DIRECT = {"SMOOTH_QUARTZ": "quartz_block_bottom", "SMOOTH_SANDSTONE": "sandstone_top",
              "SMOOTH_RED_SANDSTONE": "red_sandstone_top", "SNOW": "snow", "POWDER_SNOW": "powder_snow"}

    def resolve(self, mat: str, face: str):
        n = mat.upper()
        for suf in ("_STAIRS", "_SLAB", "_WALL"):
            if n.endswith(suf) and n[: -len(suf)] in self.DIRECT:
                n = n[: -len(suf)]
        if n in self.DIRECT and self.DIRECT[n] in self.names:
            return self.DIRECT[n]
        alias = None
        if n.endswith("_BANNER") or n.endswith("_WALL_BANNER"):
            alias = n.split("_WALL_BANNER")[0].split("_BANNER")[0] + "_WOOL"
        elif n.endswith("_CARPET"):
            alias = "MOSS_BLOCK" if n == "MOSS_CARPET" else n.replace("_CARPET", "_WOOL")
        elif n.startswith("POTTED_"):
            alias = n[len("POTTED_"):]
        elif n == "DECORATED_POT":
            alias = "TERRACOTTA"
        elif n.endswith("_HEAD") or n.endswith("_SKULL"):
            alias = "BONE_BLOCK"
        r = super().resolve(alias or mat, face)
        return r if r is not None or alias is None else super().resolve(mat, face)


def light_of(mat: str, state: str) -> int:
    if mat == "LIGHT":
        for kv in state.split(","):
            if kv.startswith("level="):
                return int(kv[6:])
        return 15
    if mat.endswith("COPPER_LANTERN"):
        return 15
    if mat.endswith("COPPER_BULB"):
        if "lit=true" not in state:
            return 0
        return 4 if "OXIDIZED" in mat else 8 if "WEATHERED" in mat else 12 if "EXPOSED" in mat else 15
    if mat in ("REDSTONE_LAMP", "CAMPFIRE", "SOUL_CAMPFIRE") or mat.endswith("CANDLE"):
        return (15 if mat != "SOUL_CAMPFIRE" else 10) if "lit=true" in state else 0
    if mat == "CAVE_VINES" or mat == "CAVE_VINES_PLANT":
        return 14 if "berries=true" in state else 0
    return EMIT.get(mat, 0)


def opaque(mat: str) -> bool:
    k = planview.kind(mat)
    return k == "full" and not any(g in mat for g in planview.GLASSY) and not mat.endswith("_LEAVES") and mat != "WATER"


def lightmap(blocks, sources):
    """Flood block light through every non-opaque cell of the bounding box (level - 1 per step)."""
    if not sources:
        return {}
    lit = {}
    q = deque()
    for p, lv in sources:
        if lit.get(p, 0) < lv:
            lit[p] = lv
            q.append(p)
    while q:
        p = q.popleft()
        lv = lit[p] - 1
        if lv <= 0:
            continue
        x, y, z = p
        for n in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
            b = blocks.get(n)
            if b is not None and opaque(b[0]):
                continue
            if lit.get(n, 0) < lv:
                lit[n] = lv
                q.append(n)
    return lit


class Camera:
    def __init__(self, eye, at, fov, w, h, ortho=None):
        self.eye = eye
        fx, fy, fz = (at[0] - eye[0], at[1] - eye[1], at[2] - eye[2])
        n = math.sqrt(fx * fx + fy * fy + fz * fz)
        self.f = (fx / n, fy / n, fz / n)
        # right = f x up(0,1,0) ; up = right x f
        rx, ry, rz = (-self.f[2], 0.0, self.f[0])
        rn = math.hypot(rx, rz) or 1
        self.r = (rx / rn, 0.0, rz / rn)
        r, f = self.r, self.f
        self.u = (r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0])
        self.w, self.h = w, h
        self.focal = (h / 2) / math.tan(math.radians(fov) / 2)
        self.ortho = ortho  # blocks per half height when orthographic

    def project(self, p):
        dx, dy, dz = p[0] - self.eye[0], p[1] - self.eye[1], p[2] - self.eye[2]
        zc = dx * self.f[0] + dy * self.f[1] + dz * self.f[2]
        xc = dx * self.r[0] + dy * self.r[1] + dz * self.r[2]
        yc = dx * self.u[0] + dy * self.u[1] + dz * self.u[2]
        if self.ortho:
            s = (self.h / 2) / self.ortho
            return (self.w / 2 + xc * s, self.h / 2 - yc * s, zc)
        if zc < 0.1:
            return None
        return (self.w / 2 + xc * self.focal / zc, self.h / 2 - yc * self.focal / zc, zc)


FACES = (  # (normal, axis, side) -> quad corners from a box
    ((1, 0, 0), lambda b: [(b[3], b[1], b[2]), (b[3], b[4], b[2]), (b[3], b[4], b[5]), (b[3], b[1], b[5])]),
    ((-1, 0, 0), lambda b: [(b[0], b[1], b[2]), (b[0], b[1], b[5]), (b[0], b[4], b[5]), (b[0], b[4], b[2])]),
    ((0, 1, 0), lambda b: [(b[0], b[4], b[2]), (b[0], b[4], b[5]), (b[3], b[4], b[5]), (b[3], b[4], b[2])]),
    ((0, -1, 0), lambda b: [(b[0], b[1], b[2]), (b[3], b[1], b[2]), (b[3], b[1], b[5]), (b[0], b[1], b[5])]),
    ((0, 0, 1), lambda b: [(b[0], b[1], b[5]), (b[3], b[1], b[5]), (b[3], b[4], b[5]), (b[0], b[4], b[5])]),
    ((0, 0, -1), lambda b: [(b[0], b[1], b[2]), (b[0], b[4], b[2]), (b[3], b[4], b[2]), (b[3], b[1], b[2])]),
)


def render(blocks, tex, cam: Camera, night=False, sky=None, grid_at=None):
    W, H = cam.w, cam.h
    sky = sky or (NIGHT_SKY if night else DAY_SKY)
    img = Image.new("RGB", (W, H), sky)
    d = ImageDraw.Draw(img)
    colours = {}
    lit = {}
    if night:
        lit = lightmap(blocks, [(p, light_of(m, s)) for p, (m, s) in blocks.items() if light_of(m, s) > 0])
    polys = []
    for (x, y, z), (mat, state) in blocks.items():
        if mat in ("AIR", "CAVE_AIR", "LIGHT", "STRUCTURE_VOID", "BARRIER"):
            continue
        key = (mat, "top")
        if key not in colours:
            for face in ("top", "side"):
                name = tex.resolve(mat, face)
                colours[(mat, face)] = planview.avg(tex.image(name)) if name else (255, 0, 255)
        emit = light_of(mat, state)
        full = opaque(mat)
        for bx in planview.boxes(mat, state, 0):
            b = (x + bx[0], y + bx[1], z + bx[2], x + bx[3], y + bx[4], z + bx[5])
            for (nx, ny, nz), quad in FACES:
                # cull faces hidden by an opaque full neighbour (only for unit faces on the block boundary)
                on_edge = (nx == 1 and bx[3] == 1) or (nx == -1 and bx[0] == 0) or (ny == 1 and bx[4] == 1) or \
                          (ny == -1 and bx[1] == 0) or (nz == 1 and bx[5] == 1) or (nz == -1 and bx[2] == 0)
                if on_edge:
                    nb = blocks.get((x + nx, y + ny, z + nz))
                    if nb is not None and opaque(nb[0]) and (full or planview.kind(nb[0]) == "full"):
                        continue
                cx = (b[0] + b[3]) / 2 + nx * 0.5 * (b[3] - b[0])
                cy = (b[1] + b[4]) / 2 + ny * 0.5 * (b[4] - b[1])
                cz = (b[2] + b[5]) / 2 + nz * 0.5 * (b[5] - b[2])
                # back-face cull
                if (cx - cam.eye[0]) * nx + (cy - cam.eye[1]) * ny + (cz - cam.eye[2]) * nz >= 0 and not cam.ortho:
                    continue
                if cam.ortho and (nx * cam.f[0] + ny * cam.f[1] + nz * cam.f[2]) >= 0:
                    continue
                pts = [cam.project(p) for p in quad(b)]
                if any(p is None for p in pts):
                    continue
                base = colours[(mat, "top" if ny == 1 else "side")]
                sun = max(0.0, nx * SUN[0] + ny * SUN[1] + nz * SUN[2])
                shade = 0.62 + 0.38 * sun + (0.06 if ny == 1 else 0)
                if night:
                    bl = emit if emit else lit.get((x + nx, y + ny, z + nz), 0)
                    shade = 0.16 + 0.06 * max(0, ny) + 0.9 * (bl / 15.0) ** 1.6
                    if emit:
                        shade = 1.05
                col = tuple(max(0, min(255, int(c * shade))) for c in base)
                depth = sum(p[2] for p in pts) / 4
                polys.append((depth, [(p[0], p[1]) for p in pts], col))
    polys.sort(key=lambda t: -t[0])
    for _, pts, col in polys:
        d.polygon(pts, fill=col)
    if grid_at is not None:
        gx, gy0, gz, top = grid_at
        for yy in range(int(gy0), int(top) + 1, 10):
            p = cam.project((gx, yy, gz))
            if p:
                d.line([(p[0] - 6, p[1]), (p[0] + 6, p[1])], fill=(255, 40, 40), width=2)
                d.text((p[0] + 8, p[1] - 6), str(yy), fill=(255, 40, 40))
    return img


def site_facing(dump: str) -> float:
    return site_info(dump)[0]


def site_info(dump: str):
    """(facing, (x, z) or None) of the dumped site from layout.yml ("# site <id>" header written by PlanDump)."""
    import re
    site = None
    with open(dump) as f:
        first = f.readline().split()
        if len(first) >= 3 and first[1] == "site":
            site = first[2]
    layout = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../plugin/src/main/resources/world/layout.yml")
    if site and os.path.exists(layout):
        for line in open(layout, encoding="utf-8"):
            if re.search(r"\bid: %s\b" % re.escape(site), line):
                m = re.search(r"facing: (-?[0-9.]+)", line)
                at = re.search(r"at: \[(-?[0-9.]+), *(-?[0-9.]+)\]", line)
                return (float(m.group(1)) if m else 0.0), ((float(at.group(1)), float(at.group(2))) if at else None)
    return 0.0, None


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("dump")
    ap.add_argument("--orbit", nargs=3, type=float, metavar=("YAW", "PITCH", "DIST"))
    ap.add_argument("--front", nargs=3, type=float, metavar=("OFFSET", "PITCH", "DIST"))
    ap.add_argument("--anchor")
    ap.add_argument("--eye", nargs=3, type=float)
    ap.add_argument("--at", nargs=3, type=float)
    ap.add_argument("--target", nargs=3, type=float)
    ap.add_argument("--facing", type=float)
    ap.add_argument("--fov", type=float, default=70)
    ap.add_argument("--size", default="720x960")
    ap.add_argument("--night", action="store_true")
    ap.add_argument("--ortho", action="store_true")
    ap.add_argument("--ground-depth", type=int, default=3)
    ap.add_argument("--radius", type=float, help="drop ground columns farther than this from the target (faster)")
    ap.add_argument("--compare")
    ap.add_argument("--grid", action="store_true")
    ap.add_argument("--jar", default="/home/user/mcclient/client.jar")
    ap.add_argument("-o", "--out", required=True)
    a = ap.parse_args()

    cells, terrain, anchors = planview.parse(a.dump)
    facing = a.facing
    if facing is None:
        facing = site_facing(a.dump)
    solid = [k for k, v in cells.items() if v[0] not in ("AIR", "CAVE_AIR", "LIGHT")]
    xs, ys, zs = [k[0] for k in solid], [k[1] for k in solid], [k[2] for k in solid]
    centre = a.target
    if centre is None:
        at_xz = site_info(a.dump)[1]
        if at_xz:
            # the statue, not the whole plan (paths, cover): cells within 24 of the site column
            near = [k for k in solid if math.hypot(k[0] - at_xz[0], k[2] - at_xz[1]) <= 24]
            g = terrain.get((int(math.floor(at_xz[0])), int(math.floor(at_xz[1]))))
            lo = g[0] if g else min(k[1] for k in near)
            centre = (at_xz[0] + 0.5, (lo + max(k[1] for k in near) + 1) / 2, at_xz[1] + 0.5)
        else:
            centre = ((min(xs) + max(xs) + 1) / 2, (min(ys) + max(ys) + 1) / 2, (min(zs) + max(zs) + 1) / 2)
    if a.radius:
        terrain = {k: v for k, v in terrain.items() if math.hypot(k[0] - centre[0], k[1] - centre[2]) <= a.radius}
    blocks = planview.world(cells, terrain, a.ground_depth)
    W, H = (int(v) for v in a.size.lower().split("x"))

    if a.eye and a.at:
        eye, at, dist = tuple(a.eye), tuple(a.at), math.dist(a.eye, a.at)
    elif a.anchor:
        an = next((x for x in anchors if x[0] == a.anchor), None)
        if an is None:
            sys.exit(f"no anchor {a.anchor}; have {[x[0] for x in anchors]}")
        x, y, z, yaw = float(an[1]), float(an[2]) + 1.62, float(an[3]), float(an[4])
        pitch = float(an[5]) if len(an) > 5 else 0.0
        # Minecraft yaw: 0 = +z (south), 90 = -x (west); pitch > 0 looks down
        fx, fz = -math.sin(math.radians(yaw)), math.cos(math.radians(yaw))
        fy = -math.sin(math.radians(pitch))
        k = math.cos(math.radians(pitch))
        eye, at, dist = (x, y, z), (x + fx * k * 50, y + fy * 50, z + fz * k * 50), 50
    else:
        if a.front:
            yaw, pitch, dist = facing + a.front[0], a.front[1], a.front[2]
        elif a.orbit:
            yaw, pitch, dist = a.orbit
        else:
            yaw, pitch, dist = facing + 25, 10, 2.2 * (max(ys) - min(ys) + 1)
        t, p = math.radians(yaw), math.radians(pitch)
        eye = (centre[0] + math.cos(t) * math.cos(p) * dist, centre[1] + math.sin(p) * dist,
               centre[2] + math.sin(t) * math.cos(p) * dist)
        at = centre
    cam = Camera(eye, at, a.fov, W, H, ortho=(0.6 * (max(ys) - min(ys) + 4)) if a.ortho else None)
    grid = (centre[0], min(ys), centre[2], max(ys)) if a.grid else None
    tex = Tex(a.jar)
    img = render(blocks, tex, cam, night=a.night, grid_at=grid)
    missing = sorted({m for m, _ in blocks.values() if tex.resolve(m, "side") is None and m not in ("AIR", "LIGHT", "CAVE_AIR")})
    if missing:
        print("no texture (drawn magenta):", ", ".join(missing))
    if a.compare:
        ref = Image.open(a.compare).convert("RGB")
        ref = ref.resize((int(ref.width * H / ref.height), H))
        both = Image.new("RGB", (ref.width + W + 8, H), (20, 20, 20))
        both.paste(ref, (0, 0))
        both.paste(img, (ref.width + 8, 0))
        img = both
    os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
    img.save(a.out)
    print(f"{a.out}  cells {len(cells)}  faces drawn from {len(blocks)} blocks  eye {tuple(round(v, 1) for v in eye)}"
          f"  height {min(ys)}..{max(ys)} ({max(ys) - min(ys) + 1})  footprint {max(xs) - min(xs) + 1}x{max(zs) - min(zs) + 1}")


if __name__ == "__main__":
    main()
