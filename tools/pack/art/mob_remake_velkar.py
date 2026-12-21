#!/usr/bin/env python3
"""Final boss 벨카르 (Velkar, 적막왕) - remade from the user's concept art (docs/concepts/velkar_concept.png,
docs/modules/mob_remake.md §6.2).

Reading of the concept, approved by the user: "침묵이 가져간 자리는 공허가 된다" - what silence takes becomes a starry
void. The shard has eaten Velkar for two hundred years, so his whole body is void (lore_velkar_voice / lore_velkar_king
in content/codex/lore_ch6_7.yml: the man who walked barefoot over the shards of the great bell and swallowed the last
piece, weeping; the cult prays with a hand on the throat, mimicking him).

Design (mob scale 1.6 x part scale ``K`` - about 4.8 blocks to the top of the bell, the tallest humanoid in the game):
- head: the whole great bell, cracked down the front, worn over the head; its lip hangs at eye level. Below the lip a
  dark void face: glowing cyan eyes, tear streaks of light, a sad mouth.
- body: a lanky starry void humanoid (indigo / violet nebula, scattered stars) with a dark ribbed chest; heavy thighs
  and calves so the legs carry the mass; bare void feet with toes.
- a tattered black cloak hanging from the shoulders that spreads to more than twice the shoulder width at the floor,
  ragged strands and holes at the hem.
- the LEFT hand clutches the throat; its index finger is missing its last joint (the handprint in the cult ledger,
  chapters 6-7) and sits right beside the glowing cyan crystal shard in the throat.
- the right hand holds a tall iron staff topped with a flanged bell-clapper head.
Separate parts (each its own display, see ``builds``):
- ``velkar_orbit_rm``: bronze fragments of the bell circling the crown (spin), more and wider in phase 2;
- ``velkar_rings_rm``: concentric cyan / violet sound rings round the throat, full bright and breathing (pulse),
  bigger while he channels (cast) and in phase 2.
Phase 2 (``p2*``): he floats (the frame lifts the feet; the boss phase adds a bob), the cloak is torn into ribbons,
crystals burst from throat and chest, light cracks run over the body, the bell is split with chunks missing and light
leaking through the crack, head thrown back in a silent scream, palms of light.

Frames: main (rest), a / b (walk, 4-beat with rest), atk (clapper raised overhead), cast (shard flare: the left hand
torn from the throat and thrust out), p2 / p2_a / p2_b (hover), p2_atk (both palms forward, also phase 2's cast pose).

Run: python3 tools/pack/art/mob_remake_velkar.py [--no-preview] [--content]
  --content  rewrites velkar's ``body:`` section in plugin/src/main/resources/content/mobs/11_velkar.yml
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_bv as kb  # noqa: E402
from mob_remake_kit_bv import (Rig, border, decal, flat, hbands, lit_flat, mat, tips, H, SIDES, FACES,  # noqa: E402,F401
                               figure, skel, IRON, STEEL, BRONZE, VERD)
from mob_remake_kit_dt import FACE_K  # noqa: E402

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_velkar.yml"
PREV = RP / "build" / "previews" / "boss_remake"
CONCEPT = ROOT / "docs" / "concepts" / "velkar_concept.png"
HEADER = ("Final boss Velkar (tools/pack/art/mob_remake_velkar.py, docs/modules/mob_remake.md §6.2): one standalone rig\n"
          "(bell head, void body, cloak, clapper staff baked into every frame; p2* = phase 2, cast = shard flare) plus\n"
          "the orbiting bell fragments and the throat's sound rings as their own parts.")

K = 1.05                      # part scale (x mob scale 1.6)
FEET = -16.0                  # model y of the ground (design space: ground at 0)
LIFT = {"p2": 1.5, "p2_a": 1.75, "p2_b": 1.25, "p2_atk": 1.5}

# ------------------------------------------------------------------------------------------- materials
SHARD = ["cyan.2", "cyan.3", "cyan.3", "cyan.4"]       # saturated glowing cyan (white only as a core pixel)
STARS = ["parch.5", "cyan.5", "parch.5", "vio.4", "cyan.4", "parch.5", "vio.5", "cyan.5"]
CLOAK = ["ink.0", "ink.1", "ink.2", "ink.3"]
BELL = ["bronze.1", "bronze.2", "bronze.3", "parch.4"]


def _smooth(u, v, k):
    """Value noise in 0..1 (bilinear between hashed lattice points) - soft nebula clouds, no blotches."""
    x0, y0 = math.floor(u), math.floor(v)
    fx, fy = u - x0, v - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    g = lambda a, b: (H(a, b, k) % 1000) / 999.0  # noqa: E731
    top = g(x0, y0) * (1 - fx) + g(x0 + 1, y0) * fx
    bot = g(x0, y0 + 1) * (1 - fx) + g(x0 + 1, y0 + 1) * fx
    return top * (1 - fy) + bot * fy


def starry(k=0, face_dark=False, crack=None, density=29, bright=False):
    """Starry void: a deep, almost even navy-violet ground, darker toward the edges and bottom of every face (so the
    thin limbs keep their volume), one or two faint soft violet nebula clouds, and sparse one-texel stars (white, pale
    cyan, a few light violet). ``crack``: overlay f(face, x, y, w, h) (phase-2 light cracks) painted on top."""
    #        edge          base           cloud         cloud core
    ramp = ["dye_indigo.0", "dye_indigo.1", "vio.1", "epic.0"]
    if bright:
        ramp = ["dye_indigo.1", "dye_indigo.2", "vio.1", "vio.2"]
    if face_dark:
        ramp = ["ink.1", "dye_indigo.0", "dye_indigo.0", "vio.1"]

    def f(face, x, y, w, h):
        if crack:
            v = crack(face, x, y, w, h)
            if v:
                return v
        fk = FACE_K[face]
        hv = H(x, y, k * 13 + fk)
        if face != "down" and hv % density == 0:
            return STARS[(hv >> 6) % len(STARS)]
        if face == "down":
            return ramp[0]
        edge = face in SIDES and ((w >= 3 and (x == 0 or x == w - 1)) or (h >= 5 and y >= h - 1))
        n = _smooth(x / 5.0, y / 6.0, k * 7 + fk)
        if edge:
            return ramp[0]
        if n > 0.9:
            return ramp[3]
        if n > 0.76:
            return ramp[2]
        return ramp[1]
    return f


def light_cracks(k=0, every=6):
    """Phase-2 light cracks: one continuous zigzag line of light down each wide-enough side face (two on wide faces),
    with a short branch."""
    def o(f, x, y, w, h):
        if f not in SIDES or w < 3 or h < 3:
            return None
        n = 1 if w < 2 * every else 2
        for i in range(n):
            c0 = (w * (i + 1)) // (n + 1) + (H(i, k, FACE_K[f]) % 3) - 1
            path = c0 + ((y // 4) % 2) * (1 if H(i, k, 3) % 2 else -1)
            if x == path and y < h - 1 and (y // 3 + i) % 4 != 3:
                return "cyan.5"
            by = 2 + H(i, k, 7) % max(1, h - 3)
            if 0 < y - by < 3 and x == path + (y - by) * (1 if H(i, k, 9) % 2 else -1):
                return "cyan.4"
        return None
    return o


def ribs(f, x, y, w, h):
    """Dark ribbed chest: grey rib bones curving down from a sternum on the front, fading round the sides; a starry
    belly shows under the last rib."""
    if f == "north":
        c = (w - 1) / 2
        d = abs(x - c)
        if y >= h - 2:
            return None
        if d < 0.6 and y < h - 3:
            return "dye_slate.2"
        # ribs: every other row, dropping one row toward the flanks (curved)
        yy = y - int(d // 3)
        if yy % 2 == 1 and 1 <= d <= c - 0.5 and yy < h - 3:
            return "dye_slate.2" if d < c - 1.5 else "dye_slate.1"
        return "dye_slate.0" if H(x, y, 3) % 5 else "ink.2"
    if f in ("east", "west"):
        if y < h - 3 and y % 2 == 1 and ((x < w - 2) if f == "east" else (x > 1)):
            return "dye_slate.1"
        if y < h - 3:
            return "dye_slate.0"
    if f == "up":
        return "ink.2"
    return None


def holes(paint, test):
    """``paint`` with transparent texels where ``test(face, x, y, w, h)`` (torn cloth)."""
    def f(face, x, y, w, h):
        if test(face, x, y, w, h):
            return None
        return paint(face, x, y, w, h)
    return f


def ragged(rows=3, k=0):
    """Torn hem: the last ``rows`` rows of side faces lose texels in a jagged run (transparent)."""
    def t(face, x, y, w, h):
        if face not in SIDES:
            return False
        cut = H(x, k, FACE_K[face] + 1) % (rows + 1)
        return y >= h - cut
    return t


def cloak_paint(k=0, lining=False, hem=True):
    over = [lambda f, x, y, w, h: "ink.3" if f in SIDES and H(x, w, 9 + k) % 6 == 0 and 0 < y < h - 2 else None,
            lambda f, x, y, w, h: "ink.0" if f in SIDES and H(x + 1, w, 9 + k) % 6 == 0 and y > 1 else None,
            lambda f, x, y, w, h: "hair_grey.0" if f in SIDES and H(x, y, 31 + k) % 41 == 0 else None]
    if lining:
        over.insert(0, lambda f, x, y, w, h: ("vio.0" if H(x, y, 17 + k) % 9 else "ink.1") if f == "north" else None)
    return holes(mat(CLOAK, *over, rim=False, low=False), ragged(3, k) if hem else (lambda *a: False))


def crack_x(ay, lip):
    """x (model units) of the crack at height ``ay``: starts at the crown, zigzags down the front, stops above the lip."""
    t = ay - lip
    return 8.6 + (0.0 if int(t) % 4 < 2 else 1.0) - (1.0 if int(t) % 7 == 3 else 0.0) + max(0.0, (t - 6) * 0.12)


def bell_paint(tier, x0, top, lip, p2=False, c0=8.0, hw=8.0, z0=None):
    """Smooth copper-bronze of the great bell. Shading runs across the WHOLE bell (world x on the front and back, world
    z on the sides, ``c0`` = bell centre, ``hw`` = the tier's half width) so the stacked tiers read as one cast surface:
    a soft highlight left of centre, mid bronze, dark rims; a little darker toward the lip. One clear crack - a dark
    one-texel zigzag down the front from the crown (light leaks through it in phase 2); rare verdigris drips."""
    def f(face, x, y, w, h):
        ay = top - y - 0.5
        t = ay - lip
        if face in ("north", "south"):
            a = x0 + x + 0.5
        else:
            a = (z0 if z0 is not None else x0) + x + 0.5
        u = (a - (c0 - hw)) / (2 * hw)
        if face in ("south", "west"):
            u = 1 - u
        if face == "north" and 2.5 < t:
            d = abs(a - crack_x(ay, lip))
            if d < 0.5:
                return ("parch.5" if int(ay) % 2 else "cyan.5") if p2 else "ink.0"
            if d < 1.0:
                return "bronze.0" if p2 else "bronze.1"
        if face == "up":
            return "bronze.2"
        if face == "down":
            return "ink.0"
        if face in SIDES and t > 4 and H(int(a), 7, FACE_K[face]) % 17 == 0 and y < h // 2:
            return "cyan.1"
        lit = 0.34 if face in ("north", "east") else 0.6
        dist = abs(u - lit)
        if face in ("south", "west"):
            dist += 0.2
        if dist < 0.12 and t > 3:
            return "parch.4" if face == "north" and dist < 0.05 and t > 6 else "bronze.3"
        if dist < 0.3:
            return "bronze.2"
        if dist < 0.5:
            return "bronze.1"
        return "bronze.0"
    return f


# ------------------------------------------------------------------------------------------- pieces
def octa(r, c, half, y0, y1, paint, name, glow=0, k_=0.72):
    """An octagonal slab (two crossed boxes) centred on (c.x, c.z) - round bell tiers."""
    cx, _, cz = c
    r.box((cx - half, y0, cz - half * k_), (cx + half, y1, cz + half * k_), paint, name=name + "x", glow=glow)
    r.box((cx - half * k_, y0, cz - half), (cx + half * k_, y1, cz + half), paint, name=name + "z", glow=glow)


def great_bell(r, c, lip_y, p2=False):
    """The cracked great bell worn over the head, lip at ``lip_y``: a clean bell silhouette - a stepped, flaring lip, a
    straight slightly tapering waist, a rounded shoulder and crown dome, a small canon - built of octagonal tiers (two
    crossed boxes) shaded as one surface. The hollow lip ring has a dark inside so the face shows under it. Phase 2: a
    chunk out of the shoulder and the lip, light leaking through the crack."""
    cx, _, cz = c
    sfx = "_p2" if p2 else ""
    k_ = 0.72
    # (top above the lip, half width)
    prof = [(2.75, 7.75), (6.5, 7.0), (9.0, 6.5), (10.5, 5.5), (11.5, 3.75)]
    y0 = lip_y + 1.5
    for i, (top, hw_) in enumerate(prof):
        y1 = lip_y + top
        bp = lambda x0, z0=None, i=i, y1=y1, hw_=hw_: bell_paint(i, x0, y1, lip_y, p2, cx, hw_, z0)  # noqa: E731
        if p2 and i == 3:
            # a chunk knocked out of the shoulder on the right
            r.box((cx - hw_, y0, cz - hw_ * k_), (cx + 1.5, y1, cz + hw_ * k_), bp(cx - hw_, cz - hw_ * k_), name=f"bt{i}a{sfx}")
            r.box((cx - hw_ * k_, y0, cz - hw_), (cx + 1.5, y1, cz + hw_), bp(cx - hw_ * k_, cz - hw_), name=f"bt{i}b{sfx}")
            r.box((cx + 3.25, y0, cz - hw_ * k_), (cx + hw_, y1, cz + hw_ * k_), bp(cx + 3.25, cz - hw_ * k_), name=f"bt{i}c{sfx}")
        else:
            r.box((cx - hw_, y0, cz - hw_ * k_), (cx + hw_, y1, cz + hw_ * k_), bp(cx - hw_, cz - hw_ * k_), name=f"bt{i}x{sfx}")
            r.box((cx - hw_ * k_, y0, cz - hw_), (cx + hw_ * k_, y1, cz + hw_), bp(cx - hw_ * k_, cz - hw_), name=f"bt{i}z{sfx}")
        y0 = y1
    top = lip_y + prof[-1][0]
    if not p2:
        # the canon (hanging loop) on the crown
        r.box((cx - 1.25, top, cz - 0.6), (cx - 0.5, top + 1.25, cz + 0.6), mat(BELL), name="canon1")
        r.box((cx - 1.25, top + 1.25, cz - 0.6), (cx + 1.25, top + 1.9, cz + 0.6), mat(BELL), name="canon2")
        r.box((cx + 0.5, top, cz - 0.6), (cx + 1.25, top + 1.25, cz + 0.6), mat(BELL), name="canon3")
    # the hollow lip: a ring of four slabs (octagon-cut), a dark ceiling inside (the bell's mouth seen from below)
    hw, t = 8.5, 1.75
    lipp = mat(["bronze.0", "bronze.1", "bronze.2", "bronze.2"], lambda f, x, y, w, h: "ink.1" if f == "down" else None,
               lambda f, x, y, w, h: "bronze.3" if f in SIDES and y == 0 else None, rim=False)
    y0, y1 = lip_y, lip_y + 1.5
    if p2:
        r.box((cx - hw * k_, y0, cz - hw), (cx - 1.75, y1, cz - hw + t), lipp, name="lipf1_p2")
        r.box((cx + 0.75, y0, cz - hw), (cx + hw * k_, y1, cz - hw + t), lipp, name="lipf2_p2")
    else:
        r.box((cx - hw * k_, y0, cz - hw), (cx + hw * k_, y1, cz - hw + t), lipp, name="lipf")
    r.box((cx - hw * k_, y0, cz + hw - t), (cx + hw * k_, y1, cz + hw), lipp, name="lipb")
    r.box((cx - hw, y0, cz - hw * k_), (cx - hw + t, y1, cz + hw * k_), lipp, name="lipl")
    r.box((cx + hw - t, y0, cz - hw * k_), (cx + hw, y1, cz + hw * k_), lipp, name="lipr")
    for sx in (-1, 1):
        for sz in (-1, 1):
            # the octagon's diagonal corners of the lip ring
            r.obox((cx + sx * hw * 0.78, (y0 + y1) / 2, cz + sz * hw * 0.78), (t, 1.5, hw * 0.62), lipp, axis="y",
                   ang=45 * sx * sz, name=f"lipc{sx}{sz}")
    r.box((cx - hw + t, y1 - 0.25, cz - hw + t), (cx + hw - t, y1, cz + hw - t),
          lambda f, x, y, w, h: "ink.0" if f == "down" else "bronze.1", name="mouth" + sfx)
    if p2:
        # light from inside the bell leaking through the crack (glowing slits proud of the front)
        for j, tt in enumerate((3.5, 5.25, 7.0, 8.75)):
            yy = lip_y + tt
            hwf = 7.0 if tt < 6.5 else 6.5
            xx = crack_x(yy + 0.6, lip_y)
            r.box((xx - 0.4, yy, cz - hwf - 0.35), (xx + 0.4, yy + 1.4, cz - hwf - 0.05), flat("cyan.5"), name=f"leak{j}", glow=15)


def void_face(r, c, chin, lip, p2=False):
    """Dark void face filling the bell's mouth, set forward so it reads under the rim from the front and at 3/4: two
    tall glowing cyan eye-slits with white cores, tear streaks of light running from them to the jaw, a downturned
    mouth (phase 2: a silent scream of light). The face is faintly self-lit so it never drops to black under the
    bell."""
    cx, _, cz = c
    head = starry(31, face_dark=True)
    fz = cz - 5.25
    r.box((cx - 4.5, chin, fz), (cx + 4.5, lip + 3.0, cz + 4.0), head, name="head", glow=3)
    ey0, ey1 = lip - 3.25, lip - 0.75
    for s in (-1, 1):
        ex = cx + s * 2.0
        # eye: a tall glowing slit, white core
        r.box((ex - 0.65, ey0, fz - 0.3), (ex + 0.65, ey1, fz), flat("cyan.4"), name=f"eye{s}", glow=15)
        r.box((ex - 0.25, ey0 + 0.5, fz - 0.4), (ex + 0.25, ey1 - 0.4, fz - 0.3), flat("parch.5"), name=f"pupil{s}", glow=15)
        # tears: a streak from under each eye to the jaw, and a shorter outer one
        r.box((ex - 0.25, chin + 0.5, fz - 0.25), (ex + 0.25, ey0, fz - 0.05), flat("cyan.3"), name=f"tear{s}", glow=13)
        r.box((ex + s * 0.85 - 0.2, chin + 1.75, fz - 0.2), (ex + s * 0.85 + 0.2, ey0 + 0.5, fz - 0.05), flat("cyan.2"),
              name=f"tearb{s}", glow=11)
    my = chin + 0.75
    if not p2:
        # downturned mouth: a short top bar with its corners dropping
        r.box((cx - 0.75, my + 0.75, fz - 0.25), (cx + 0.75, my + 1.25, fz - 0.05), flat("cyan.4"), name="mouth_t", glow=13)
        for s in (-1, 1):
            r.box((cx + s * 1.0 - 0.25, my, fz - 0.25), (cx + s * 1.0 + 0.25, my + 1.0, fz - 0.05),
                  flat("cyan.4"), name=f"mouth_c{s}", glow=13)
    else:
        # silent scream: a tall open mouth of light
        r.box((cx - 1.25, chin + 0.25, fz - 0.25), (cx + 1.25, my + 1.75, fz - 0.05), flat("cyan.4"), name="scream", glow=15)
        r.box((cx - 0.6, chin + 0.75, fz - 0.35), (cx + 0.6, my + 1.25, fz - 0.25), flat("parch.5"), name="scream2", glow=15)


def throat_shard(r, nb, flare=False, burst=False):
    """The resonance shard lodged in the throat: a glowing white-cyan diamond (45 degrees about z)."""
    x, y, z = nb
    c = (x + 0.75, y + 0.5, z - 3.0)
    r.obox(c, (2.0, 2.0, 1.5), mat(SHARD, lambda f, x_, y_, w, h: "cyan.4" if f == "north" and (x_ == 0 or y_ == 0) else None,
                                   rim=False), axis="z", ang=45, name="shard", glow=15)
    r.obox((c[0], c[1], c[2] - 0.8), (0.5, 0.5, 0.3), flat("parch.5"), axis="z", ang=45, name="shardcore", glow=15)
    # glowing veins spreading from it over the throat
    for s in (-1, 1):
        r.box((c[0] + s * 1.4 - 0.2, c[1] - 1.75, z - 2.5), (c[0] + s * 1.4 + 0.2, c[1] + 0.25, z - 2.25), flat("cyan.2"),
              name=f"vein{s}", glow=11)
    if flare:
        r.obox((c[0], c[1], c[2] - 1.0), (4.5, 4.5, 0.5), flat("cyan.3@150"), axis="z", ang=45, name="flare", glow=15)
        r.obox((c[0], c[1], c[2] - 1.2), (2.75, 2.75, 0.5), flat("cyan.4@200"), axis="z", ang=45, name="flare2", glow=15)
    return c


def crystal(r, base, ang, ln, w, name, axis="x", glow=15):
    """A burst crystal: a glowing column with a narrower tip along an angle (yz plane for axis x, xy for z)."""
    plane = "yz" if axis == "x" else "xy"
    col = mat(SHARD, lambda f, x, y, ww, hh: "cyan.4" if f in ("up", "north", "west") and x == 0 else None, rim=False)
    m = r.seg(base, ang, ln * 0.65, w, w, col, plane=plane, name=name, glow=glow)
    r.seg(m, ang, ln * 0.35, w * 0.55, w * 0.55, flat("cyan.4"), plane=plane, name=name + "t", glow=glow)


def left_hand(r, hc, short=True, open_=False):
    """The left hand clutching the throat, back of the hand to the front: palm, four fingers pointing up, thumb toward
    the middle. The index finger (next to the thumb, nearest the shard) lacks its last joint: a short stump with a pale
    scarred tip - the handprint of the cult ledger."""
    x, y, z = hc
    vp = starry(41, bright=True)
    r.box((x - 1.6, y - 1.4, z - 0.85), (x + 1.6, y + 1.25, z + 0.85), vp, name="lpalm")
    fz0, fz1 = z - 0.7, z + 0.5
    fingers = [  # (x centre, length) from the thumb side: index, middle, ring, little
        (x + 1.2, 1.1 if short else 3.0), (x + 0.4, 3.5), (x - 0.4, 3.25), (x - 1.2, 2.5)]
    if open_:
        fingers = [(fx, ln * 0.85) for fx, ln in fingers]
    for i, (fx, ln) in enumerate(fingers):
        r.box((fx - 0.36, y + 1.25, fz0), (fx + 0.36, y + 1.25 + ln, fz1), starry(43 + i, bright=True), name=f"lfin{i}")
    if short:
        fx, ln = fingers[0]
        # the stump: a pale scarred cap where the last joint should be
        r.box((fx - 0.38, y + 1.25 + ln - 0.05, fz0 - 0.05), (fx + 0.38, y + 1.25 + ln + 0.3, fz1 + 0.05),
              flat("vio.4"), name="lstump", glow=4)
    # thumb: from the palm's inner edge, up and in toward the shard
    r.box((x + 1.4, y - 0.75, fz0 + 0.1), (x + 2.3, y + 1.4, fz1 - 0.1), vp, axis="z", ang=-45,
          origin=(x + 1.6, y - 0.75, z), name="lthumb")


def right_fist(r, hc):
    x, y, z = hc
    vp = starry(47, bright=True)
    r.box((x - 1.35, y - 1.35, z - 1.35), (x + 1.35, y + 1.35, z + 1.35), vp, name="rfist")
    for i in range(3):
        r.box((x - 1.45, y + 0.9 - i * 0.8, z - 1.45), (x + 0.8, y + 0.5 - i * 0.8, z - 1.3), flat("dye_indigo.0"), name=f"rknk{i}")


def foot_toes(r, foot, side):
    """A row of four bare void toes in front of the skeleton's foot (``foot`` = its point: ankle x, sole centre y)."""
    x, y, z = foot
    y0 = y - 0.75
    front = z - 4.75 * 0.75
    for i in range(4):
        tx = x - 1.05 + i * 0.7
        r.box((tx - 0.3, y0, front - 0.9), (tx + 0.3, y0 + 0.9 - 0.1 * abs(1.5 - i), front + 0.2), starry(57 + i),
              name=f"toe{side}{i}")


def clapper_staff(r, hand, ang=180.0, up=21.0, down=13.25, name="st"):
    """Tall iron staff topped with a flanged bell-clapper head; ``ang`` = yz angle of the head direction from the hand
    (180 = straight up)."""
    rod = mat(IRON, hbands("steel.2", 4, 0, SIDES), lambda f, x, y, w, h: "steel.3" if f == "west" and y % 4 == 1 else None)
    rise = -math.cos(math.radians(ang))
    if rise > 0.3:   # keep the head inside the model box (design y <= 47.5 above the frame's feet)
        up = min(up, (47.5 + FEET - r.feet - hand[1]) / rise - 10.25)
    top = r.seg(hand, ang, up, 1.25, 1.25, rod, name=name + "rod")
    r.seg(hand, ang + 180, down, 1.25, 1.25, rod, name=name + "rodb")
    with kb.held(r, top, ang):
        tx, ty, tz = top
        iron = mat(["ink.2", "steel.0", "steel.1", "steel.2"], border("ink.1", SIDES, "b"))
        r.box((tx - 1.25, ty - 0.5, tz - 1.25), (tx + 1.25, ty + 1.0, tz + 1.25), iron, name=name + "collar")
        r.box((tx - 0.75, ty + 1.0, tz - 0.75), (tx + 0.75, ty + 2.0, tz + 0.75), iron, name=name + "neck")
        # clapper bulb: a long iron pear, flanged on four sides like a mace
        r.box((tx - 1.75, ty + 2.0, tz - 1.75), (tx + 1.75, ty + 7.5, tz + 1.75), iron, name=name + "bulb")
        r.box((tx - 1.25, ty + 7.5, tz - 1.25), (tx + 1.25, ty + 8.75, tz + 1.25), iron, name=name + "bulbt")
        fl = mat(["ink.1", "ink.2", "steel.0", "steel.1"], lambda f, x, y, w, h: "steel.2" if y == 0 else None)
        for i, (dx, dz) in enumerate(((1, 0), (-1, 0), (0, 1), (0, -1))):
            x0, x1 = (tx + dx * 1.6, tx + dx * 3.0) if dx else (tx - 0.35, tx + 0.35)
            z0, z1 = (tz + dz * 1.6, tz + dz * 3.0) if dz else (tz - 0.35, tz + 0.35)
            r.box((min(x0, x1), ty + 3.0, min(z0, z1)), (max(x0, x1), ty + 6.5, max(z0, z1)), fl, name=f"{name}fl{i}")
        # the eye at the top (where the clapper once hung in the bell)
        r.box((tx - 0.9, ty + 8.75, tz - 0.4), (tx + 0.9, ty + 10.0, tz + 0.4), iron, name=name + "eye")
        r.box((tx - 0.4, ty + 9.25, tz - 0.45), (tx + 0.4, ty + 9.6, tz + 0.45), flat("ink.0"), name=name + "eyeh")
    end = kb.along(hand, ang + 180, down)
    # heavy ferrule at the bottom
    r.obox(end, (2.0, 2.0, 2.0), mat(["ink.1", "steel.0", "steel.1", "steel.2"]), name=name + "ferrule")
    return top


# ------------------------------------------------------------------------------------------- cloak
def cloak(r, pts, sway=0.0, lift=0.0):
    """Tattered black cloak from the shoulders, flaring out to ~36 units at the hem: stacked back panels, a leaned side
    panel each side closing the triangle, ragged strands below."""
    z = pts["hip"][2]
    ty = pts["torso_top"] + 0.25
    zb = z + 2.75                     # behind the back
    bottom = 1.5 - lift if lift else 1.5
    bottom = max(0.25, bottom)
    n = 6
    tier_h = (ty - bottom) / n
    for i in range(n):
        y1 = ty - i * tier_h
        y0 = y1 - tier_h - 0.6
        t = (i + 0.5) / n
        hw = 6.75 + t * 10.25
        xo = sway * t
        zz = zb + i * 0.55
        p = cloak_paint(i, lining=True, hem=i == n - 1)
        r.box((8 - hw + xo, max(0.0, y0), zz), (8 + hw + xo, y1, zz + 1.25), p, name=f"cl{i}")
    # side panels: leaned 22.5 degrees out from the shoulder tips, spanning front to back
    ln = (ty - bottom) / math.cos(math.radians(22.5))
    for s in (-1, 1):
        top = (8 + s * 6.5, ty, z)
        with r.lean(top, 22.5 * s, "z"):
            r.box((top[0] - 0.65, top[1] - ln, z - 1.5), (top[0] + 0.65, top[1], zb + 3.5), cloak_paint(7 + s), name=f"cls{s}")
    # shoulder mantle
    r.box((8 - 7.0, ty - 2.0, z + 1.0), (8 + 7.0, ty + 0.5, zb + 1.2), mat(CLOAK, border("ink.3", SIDES, "b"),
          lambda f, x, y, w, h: "ink.3" if f == "up" and x % 4 == 1 else None), name="mantle")
    # ragged strands hanging below the hem
    hem = bottom
    for j in range(11):
        hx = 8 - 16.0 + j * 3.2 + (H(j, 3) % 3) * 0.4 + sway
        ln_ = 1.5 + H(j, 5) % 4 * 1.0
        y0 = max(0.0, hem - ln_)
        zz = zb + (n - 1) * 0.55 + (H(j, 2) % 2) * 0.3
        if y0 < hem:
            r.box((hx - 0.5, y0, zz), (hx + 0.5, hem + 0.5, zz + 1.0), mat(CLOAK, tips("ink.0", 1, SIDES)), name=f"strand{j}")


def ribbons(r, pts, lift):
    """Phase 2: the cloak torn into ribbons streaming down and out from the shoulders (he hovers)."""
    z = pts["hip"][2]
    ty = pts["torso_top"] + 0.25
    rp = [cloak_paint(20 + i) for i in range(3)]
    specs = [  # (x at the shoulder, lean about z, length, lean back about x)
        (-6.5, -45, 14.0, -22.5), (-5.0, -22.5, 22.0, -22.5), (-3.0, -22.5, 17.0, 0), (-1.25, 0, 24.0, -22.5),
        (1.25, 0, 20.0, -22.5), (3.0, 22.5, 23.0, 0), (5.0, 22.5, 16.0, -22.5), (6.5, 45, 13.0, -22.5)]
    for i, (dx, a, ln, back) in enumerate(specs):
        top = (8 + dx, ty, z + 3.75)
        ln = min(ln, ty + lift - 0.5)
        with r.lean(top, back, "x"):
            with r.lean(top, a, "z"):
                r.box((top[0] - 0.9, top[1] - ln, top[2]), (top[0] + 0.9, top[1], top[2] + 0.75), rp[i % 3], name=f"rib{i}")
    r.box((8 - 7.0, ty - 2.0, z - 2.5), (8 + 7.0, ty + 0.75, z + 4.0), mat(CLOAK, border("ink.3", SIDES, "b")), name="mantle_p2")


# ------------------------------------------------------------------------------------------- the king
def velkar():
    r = Rig("velkar", "velkar, king of silence: whole cracked great bell over a weeping void face, starry void body, "
            "wide tattered cloak, left hand with the short index finger on the throat shard, iron clapper staff",
            tex=512, feet=FEET)
    # lanky: long thin limbs, narrow waist, thin ribbed chest - his presence comes from the height, the bell and the
    # cloak, not from bulk
    S = skel(1.0, foot=(2.75, 1.5, 4.75), shin=8.25, shin_w=2.4, thigh=8.0, thigh_w=2.75, leg_gap=1.9,
             pelvis=(6.0, 2.5, 3.75), torso=(9.5, 9.0, 4.5), waist=4.75, shoulder_in=0.5, upper=7.75, upper_w=2.3,
             fore=7.5, fore_w=2.1, hand=(2.6, 2.6, 2.6), neck=0.75, neck_w=2.4)
    frames = {
        # name: pose
        "main": {"arm_l": ("free", 45, 135, "open"), "arm_r": ("xy", 22.5, 22.5)},
        "a": {"arm_l": ("free", 45, 135, "open"), "arm_r": ("xy", 22.5, 22.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_l": ("free", 45, 135, "open"), "arm_r": ("xy", 22.5, 0), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": {"arm_l": ("free", 45, 135, "open"), "arm_r": (90, 135), "head": (0, 0), "leg_l": (22.5, 0),
                "leg_r": (-22.5, -22.5)},
        "cast": {"arm_l": (90, 90), "arm_r": ("xy", 45, 45), "head": (-22.5, 0), "leg_l": (0, 0), "leg_r": (-22.5, 0)},
        "p2": {"arm_l": ("xy", 45, 67.5), "arm_r": ("xy", 45, 67.5), "head": (0, 0), "leg_l": (22.5, 0),
               "leg_r": (0, -22.5)},
        "p2_a": {"arm_l": ("xy", 45, 45), "arm_r": ("xy", 67.5, 67.5), "head": (0, 0), "leg_l": (0, 0),
                 "leg_r": (22.5, 0)},
        "p2_b": {"arm_l": ("xy", 67.5, 67.5), "arm_r": ("xy", 45, 45), "head": (0, 0), "leg_l": (22.5, 22.5),
                 "leg_r": (0, -22.5)},
        "p2_atk": {"arm_l": (67.5, 90), "arm_r": (67.5, 90), "head": (0, 0), "leg_l": (22.5, 0), "leg_r": (0, -22.5)},
    }
    for fr, pose in frames.items():
        r.frame(fr)
        p2 = fr.startswith("p2")
        lift = LIFT.get(fr, 0.0)
        r.feet = FEET + lift
        sway = {"a": 1.25, "b": -1.25, "p2_a": 1.0, "p2_b": -1.0}.get(fr, 0.0)
        cr = light_cracks(3) if p2 else None
        sfx = "_p2" if p2 else ""
        limb = starry(1, crack=cr)
        torso = mat(["ink.1", "dye_slate.0", "dye_slate.0", "dye_slate.1"], ribs, light_cracks(9, 4) if p2 else (lambda *a: None))
        P = {"thigh": starry(2, crack=cr), "shin": starry(3), "foot": starry(4), "pelvis": starry(5, crack=cr),
             "waist": starry(6, crack=cr), "torso": torso, "upper": limb, "fore": starry(7, crack=cr),
             "hand": starry(8), "neck": starry(9, face_dark=True), "shoulder": starry(10, crack=cr), "knee": starry(11)}
        # p2 paints (light cracks) need their own atlas cells: a texture key suffix on every same-named box
        r.ksfx = "_p2" if p2 else ""

        def head(r, pts, p2=p2, fr=fr):
            nx, ny, nz = pts["neck"]
            chin = ny - 0.5
            lip = chin + 5.0
            c = (8.0, 0, nz)
            void_face(r, c, chin, lip, p2)
            great_bell(r, c, lip, p2)

        def over(r, pts, fr=fr, p2=p2, sway=sway, lift=lift):
            nb = pts["neck_base"]
            # ---- cloak
            if p2:
                ribbons(r, pts, lift)
            else:
                cloak(r, pts, sway)
            # ---- the shard in the throat (+ the left hand clutching it)
            cast = fr == "cast"
            c = throat_shard(r, nb, flare=cast)
            if fr == "main":
                r.shard_c = c
            if fr in ("main", "a", "b", "atk"):
                hx, hy, hz = pts["hand_l"]
                left_hand(r, (c[0] - 2.9, c[1] - 2.4, c[2] + 0.3))
            elif cast:
                # the hand torn away and thrust forward, fingers open, the stump still showing
                hx, hy, hz = pts["hand_l"]
                left_hand(r, (hx, hy - 0.5, hz), open_=True)
            # ---- chest burst and palms of light (phase 2)
            if p2:
                base = (c[0] - 0.9, c[1] - 0.5, c[2] + 0.75)
                r.box((base[0] - 2.25, base[1] - 3.5, base[2] - 0.5), (base[0] + 2.25, base[1] + 1.5, base[2] + 1.0),
                      mat(SHARD), name="burstcore", glow=15)
                crystal(r, base, 135, 6.5, 1.75, "cr0")
                crystal(r, (base[0] - 2.0, base[1], base[2]), 202.5, 6.0, 1.5, "cr1", axis="z")
                crystal(r, (base[0] + 2.0, base[1], base[2]), 157.5, 6.0, 1.5, "cr2", axis="z")
                crystal(r, (base[0] - 1.25, base[1] - 3.5, base[2]), 112.5, 5.0, 1.5, "cr3")
                crystal(r, (base[0] + 1.75, base[1] - 5.0, base[2] + 0.25), 135, 4.25, 1.25, "cr4", axis="z")
                crystal(r, (base[0] - 2.5, base[1] - 1.0, base[2] + 0.5), 225, 5.0, 1.25, "cr5", axis="z")
                for sfx_ in ("l", "r"):
                    hx, hy, hz = pts["hand_" + sfx_]
                    r.box((hx - 1.25, hy - 1.25, hz - 1.9), (hx + 1.25, hy + 1.25, hz - 1.6), flat("cyan.5"),
                          name=f"palm{sfx_}", glow=15)
                    if fr == "p2_atk":
                        crystal(r, (hx, hy, hz - 1.5), 112.5, 3.0, 1.0, f"pcr{sfx_}")
            # ---- the right hand and the clapper staff
            if not p2:
                hr = pts["hand_r"]
                right_fist(r, hr)
                if fr == "atk":
                    clapper_staff(r, hr, ang=157.5, up=11.0, down=7.0)
                elif fr == "cast":
                    clapper_staff(r, hr, ang=180.0, up=19.0, down=min(hr[1] - 1.0, 12.0))
                else:
                    clapper_staff(r, hr, ang=180.0, up=20.0, down=hr[1] - 1.0)
        pts = figure(r, S, pose, P, head=head, over=over)
        # bare feet with toes over the skeleton's plain feet
        for side, key in ((-1, "foot_l"), (1, "foot_r")):
            foot_toes(r, pts[key], side)
        r.ksfx = ""
    r.feet = FEET
    return r


# ------------------------------------------------------------------------------------------- spinning / breathing parts
def bell_fragment(r, c, size, ang, tone, name, glow=0, axis="z"):
    """A curved shard of the great bell: bronze outer face, dark inside, a bright broken edge."""
    p = mat(tone, lambda f, x, y, w, h: "parch.4" if f in SIDES and y == 0 else None,
            lambda f, x, y, w, h: "ink.1" if f == "south" else None,
            lambda f, x, y, w, h: "cyan.1" if f in SIDES and H(x, y, 11) % 9 == 0 else None)
    r.obox(c, size, p, axis=axis, ang=ang, name=name, glow=glow)


def velkar_orbit():
    """Spin part: fragments of the great bell circling the crown (main) and blown wider, more and with glowing slivers
    in phase 2 (p2). Built in the rig's own space (same feet and scale), so the spin axis is the body's centre line."""
    r = Rig("velkar_orbit", "velkar orbit: great-bell fragments floating round the bell crown", tex=128, feet=FEET)
    tone = [BELL, ["bronze.0", "bronze.1", "bronze.2", "bronze.3"], ["bronze.1", "bronze.2", "bronze.2", "bronze.3"]]
    for fr in ("main", "p2"):
        r.frame(fr)
        p2 = fr == "p2"
        lift = LIFT["p2"] if p2 else 0.0
        n = 13 if p2 else 9
        for i in range(n):
            a = math.radians(i * 360 / n + 7)
            # above and round the crown (the bell's shoulder is ~6 wide there), so the fragments frame the dome
            # instead of crossing the bell's face
            rad = (11.5 + (i % 3) * 1.25) if not p2 else (12.5 + (i % 4) * 1.75)
            y = min(45.0, 42.0 + (i % 3) * 1.25 + (H(i, 4) % 3) * 0.5 + (lift * 0.5 if p2 else 0))
            x, z = 8 + math.sin(a) * rad, 8 + math.cos(a) * rad
            if p2 and i % 4 == 1:
                r.obox((x, y, z), (0.9, 2.75, 0.9), mat(SHARD), axis="z", ang=22.5, name=f"sl{i}", glow=15)
                continue
            big = 1.0 if i % 3 else 1.35
            bell_fragment(r, (x, y, z), (2.5 * big, 2.0 * big, 1.0), 22.5 * (1 if i % 2 else -1), tone[i % 3], f"o{i}")
            if i % 2 == 0:
                bell_fragment(r, (x + 1.5, y + 2.0, z - 0.5), (1.0, 0.9, 0.6), 45, tone[(i + 1) % 3], f"ob{i}")
    return r


def ring_arcs(r, cz, radii, span, tones, name, glow=15, w=0.9, gap=None, cy=8.0):
    """Side arcs '((( )))' of concentric rings in the xy plane round the model centre (8, 8, cz): segments along the
    arc, each turned to the nearest 22.5-degree tangent."""
    for ri, (rad, tone) in enumerate(zip(radii, tones)):
        steps = max(3, int(rad * math.radians(2 * span) / 1.4))
        for side in (-1, 1):
            for j in range(steps + 1):
                t = -span + 2 * span * j / steps
                if gap and abs(t) < gap:
                    continue
                a = math.radians(t)
                x = 8 + side * rad * math.cos(a)
                y = cy + rad * math.sin(a)
                seg_len = rad * math.radians(2 * span) / steps + 0.35
                r.obox((x, y, cz), (w, seg_len, w * 0.8), flat(tone), axis="z", ang=-side * t,
                       name=f"{name}{ri}{side}{j}", glow=glow, key=f"{name}{ri}")


def velkar_rings():
    """Breathing part: concentric sound rings round the throat shard, model centre = the shard. main: three arcs a side
    (cyan, cyan, violet); cast: a fourth ring and longer arcs (the shard flares); p2: bigger, closing almost to full
    circles behind the burst crystals."""
    r = Rig("velkar_rings", "velkar sound rings: concentric cyan and violet arcs round the throat shard", tex=64, feet=0.0)
    r.frame("main")
    ring_arcs(r, 8.0, (8.0, 10.0, 12.0), 26, ("cyan.4", "cyan.3", "vio.2"), "a", w=0.7)
    r.frame("cast")
    ring_arcs(r, 8.0, (7.5, 9.75, 12.0, 14.25), 32, ("cyan.4", "cyan.4", "cyan.3", "vio.2"), "c", w=0.75)
    r.frame("p2")
    ring_arcs(r, 8.0, (9.0, 11.5, 14.0), 40, ("cyan.4", "cyan.3", "vio.2"), "p", w=0.75, cy=8.0 + LIFT["p2"])
    return r


# ------------------------------------------------------------------------------------------- content / preview
def throat_at(rig):
    """Body-space point (blocks, base scale 1) of the throat shard in the rest frame, for the rings part."""
    # the shard centre recorded while building the main frame (design space: ground 0)
    sx, sy, sz = rig.shard_c
    return [0, round(sy * K / 16, 4), round(-(sz - 8) * K / 16, 4)]


def builds():
    v = velkar()
    o = velkar_orbit()
    g = velkar_rings()
    ry = throat_at(v)
    opts = {
        "shadow": 0.9, "plate_lift": 1.4, "scale": K, "walk": ["a", "main", "b", "main"], "attack": "atk",
        "extra": [f"{{model: {o.mid()}, at: [0, {v.at_y(K)}, 0], scale: {K}, spin: 30}}",
                  f"{{model: {g.mid()}, at: [0, {ry[1]}, {ry[2]}], scale: {K}, glow: 15, pulse: 0.12}}"],
        "tail": ["    ambient: {particle: glow, count: 2, spread: 0.9, speed: 0.01, at: [0, 2.6, 0.2], every: 8}",
                 "    fx:",
                 "      attack: {particle: scrape, count: 18, speed: 0.35, ring: 0.5, at: [0.75, 0.25, 0.9]}",
                 f"      cast: {{particle: glow, count: 20, speed: 0.25, ring: 0.6, at: [0, {ry[1]}, {ry[2]}]}}"],
    }
    return [(v, opts), (o, None), (g, None)]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--content", action="store_true")
    a = ap.parse_args(argv)
    bl = builds()
    rigs = [b for b, _ in bl]
    kb.write(rigs, ITEMS, HEADER)
    for r in rigs:
        print(r.mob, kb.count(r))
    if a.content:
        kb.apply_content([(b, o) for b, o in bl if o is not None])
    if not a.no_preview:
        print(kb.sheet(rigs[:1], PREV / "velkar_rig_frames.png", scale=5, size=(300, 300)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
