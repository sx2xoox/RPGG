#!/usr/bin/env python3
"""Authoring script for weapons batch A (greatsword, sword_shield, daggers, bow x 8 bands + set weapons
+ legendary inventory icons).

    python3 tools/pack/art/weapons_a.py          # rewrites resourcepack/sprites/item/weapon/<id>.yml

Every drawing is placed by hand in the diagonal frame of wpn_canvas (d = x - y along the blade,
t = x + y across it) plus hand-painted pixel blocks for ornaments; the 1px ink.1 outline is added
automatically. Light comes from the top-left: the upper-left edge of a blade (small t) is lit, the
lower-right edge (large t) is in shadow. The written sprite YAML files are the shipped source.

Band language (docs/ART.md §16):
  fields    plain grey iron, ash-wood, tan leather           - no ornament
  rustwood  rust-bitten iron, saw teeth, cog fittings        - bronze rust
  dunes     sea-glass blades, sandstone + bronze fittings     - sky glint
  tundra    frost-steel, white rime crystals, blue wraps      - ice spikes
  mire      soot-black ash steel, ember cracks, charred cloth - smoulder
  deep      void-steel, violet fissures, tendrils             - vio glow
  belfry    bright steel + engraved gold bell fittings, ruby  - ornate gold
  resonant  cyan resonance crystal in gold, ring halo         - most ornate
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from wpn_canvas import Canvas  # noqa: E402

ROOT = HERE.parents[2]
OUT = ROOT / "resourcepack" / "sprites" / "item" / "weapon"

BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]

# ----------------------------------------------------------------------------------------------
# Band material keys. Letters are shared by every family so a band reads the same everywhere:
#   A B C D  blade ramp (A = lit edge highlight ... D = shadow edge)
#   g h j    fitting ramp (guard / pommel / bands), g lightest
#   w W      grip wrap (w light, W dark)
#   e E      accent (gem / glow / rime / ember), e bright
#   s S      secondary material (shield face, bow limb, wood)
# ----------------------------------------------------------------------------------------------
MAT = {
    "fields": dict(A="steel.3", B="steel.2", C="steel.2", D="steel.1",
                   g="wood.3", h="wood.2", j="wood.1", w="leather.3", W="leather.2",
                   e="steel.3", E="steel.1", s="wood.2", S="wood.1", k="wood.0"),
    "rustwood": dict(A="steel.2", B="steel.1", C="bronze.2", D="bronze.1",
                     g="bronze.3", h="bronze.2", j="bronze.1", w="wood.2", W="wood.1",
                     e="legendary.1", E="bronze.0", s="steel.1", S="steel.0", k="bronze.0"),
    "dunes": dict(A="frost.2", B="cyan.4", C="cyan.3", D="cyan.2",
                  g="parch.4", h="parch.2", j="parch.1", w="gold.3", W="gold.2",
                  e="frost.1", E="cyan.1", s="parch.3", S="parch.2", k="gold.1"),
    "tundra": dict(A="frost.2", B="steel.3", C="steel.2", D="steel.1",
                   g="frost.2", h="frost.1", j="frost.0", w="mp.1", W="mp.0",
                   e="frost.2", E="frost.0", s="parch.5", S="parch.3", k="parch.2"),
    "mire": dict(A="steel.2", B="steel.1", C="ink.4", D="ink.3",
                 g="steel.1", h="steel.0", j="ink.2", w="cloth.1", W="cloth.0",
                 e="fire.1", E="fire.0", s="ink.4", S="ink.3", k="ink.2"),
    "deep": dict(A="vio.2", B="ink.4", C="ink.3", D="ink.2",
                 g="steel.1", h="steel.0", j="ink.2", w="vio.2", W="vio.1",
                 e="void.2", E="void.1", s="vio.1", S="vio.0", k="ink.2"),
    "belfry": dict(A="physical.2", B="steel.3", C="steel.2", D="steel.1",
                   g="gold.5", h="gold.4", j="gold.2", w="hp.1", W="hp.0",
                   e="hp.2", E="hp.1", s="gold.3", S="gold.1", k="gold.0"),
    "resonant": dict(A="cyan.5", B="cyan.4", C="cyan.3", D="cyan.2",
                     g="gold.5", h="gold.4", j="gold.2", w="cyan.1", W="cyan.0",
                     e="cyan.5", E="cyan.3", s="cyan.2", S="cyan.1", k="gold.1"),
}


def canvas(band, extra=None, w=16, h=16):
    keys = dict(MAT[band])
    if extra:
        keys.update(extra)
    return Canvas(keys, w, h)


def blade_shade(lit=13, shadow=16, mid=None):
    """Across-blade ramp: lit edge A, B, C..., shadow edge D."""
    def f(d, t):
        if t <= lit:
            return "A"
        if t >= shadow:
            return "D"
        if mid is not None and t == mid:
            return "C"
        return "B"
    return f


# ================================================================================ helpers
def tipcut(maxd, f, wide=15):
    """Tapers a blade: the last two diagonals keep only t <= wide so the tip comes to a point."""
    def g(d, t):
        if d >= maxd - 1 and t > wide:
            return None
        return f(d, t)
    return g


def sh4(d, t):
    """Four-tone blade across t 13..16: lit edge, flat, flat shadow, shadow edge."""
    return "A" if t <= 13 else "B" if t == 14 else "C" if t == 15 else "D"


def grip(c, d0, d1, light="w", dark="W", band=3, t0=14):
    """Two-pixel wrapped grip along the axis; every `band`-th turn of the wrap is dark."""
    c.diag(d0, d1, t0, t0 + 1, lambda d, t: dark if (d % band == 0 or t == t0 + 1) else light)


def guard(c, d0, d1, t0, t1, lo=12, hi=16, keys="ghj"):
    """Cross-guard bar perpendicular to the blade; lit at the upper-left end."""
    c.diag(d0, d1, t0, t1, lambda d, t: keys[0] if t <= lo else (keys[1] if t <= hi else keys[2]))


# ================================================================================ greatswords
# Shared frame: blade d -1..12 (t 13..16), guard d -3..-2, grip d -9..-4, pommel d -12..-10.
def gs_fields():
    c = canvas("fields")
    c.diag(-1, 12, 13, 16, tipcut(12, blade_shade(13, 16, 15)))
    guard(c, -3, -2, 9, 20, 11, 17)
    grip(c, -9, -4)
    c.diag(-12, -10, 13, 16, lambda d, t: "B" if t <= 14 else "D")
    return c


def gs_rustwood():
    c = canvas("rustwood", dict(A="steel.3", B="steel.2", C="steel.1", D="steel.1", r="bronze.2", R="bronze.1",
                                g="bronze.2", h="bronze.1", j="bronze.0"))
    c.diag(-1, 12, 13, 16, tipcut(12, sh4))
    for k in (0, 4, 8):                       # saw teeth pointing up-left off the spine
        c.diag(k, k, 12, 12, "B")
        c.diag(k + 1, k + 1, 11, 11, "A")
    c.pts([(8, 6), (9, 6), (10, 4)], "r")    # rust blooms on the flat
    c.pts([(9, 7), (11, 4)], "R")
    guard(c, -3, -2, 10, 19)
    c.pts([(4, 7), (8, 10)], "j")             # bolt heads
    grip(c, -9, -4)
    c.diag(-12, -10, 13, 16, lambda d, t: "g" if t <= 13 else ("h" if t <= 15 else "j"))
    return c


def gs_dunes():
    c = canvas("dunes", dict(y="gold.4", Y="gold.2", n="legendary.2"))
    c.diag(-1, 12, 13, 16, tipcut(12, sh4))
    c.diag(1, 8, 17, 17, "D")                 # glass belly swells on the shadow side
    c.diag(2, 7, 17, 18, lambda d, t: "E" if t == 18 else "D")
    for d in (3, 4):                          # sun glint splitting across the glass
        c.diag(d, d, 14, 16, "A")
    guard(c, -3, -2, 10, 19)                  # sandstone crescent, horns curling to the blade
    c.pts([(4, 5), (9, 10)], "h")
    c.pts([(4, 4)], "g")
    c.pts([(10, 10)], "j")
    grip(c, -9, -4, "y", "Y")
    c.diag(-12, -10, 13, 16, lambda d, t: "n" if t <= 14 else "Y")   # amber bead
    return c

def gs_tundra():
    """Frost steel: white rime on the lit edge, two rime nubs grown onto the shadow edge, steel guard whose
    ends turn into ice-crystal points, blue wrap, ice-diamond pommel. Every ice piece touches the metal."""
    c = canvas("tundra", dict(F="frost.1", G="frost.0", m="steel.2", M="steel.1", n="steel.0"))
    c.diag(-1, 12, 13, 16, tipcut(12, sh4))
    c.diag(1, 9, 16, 16, lambda d, t: "F" if d in (3, 7) else "D")      # rime spots on the shadow edge
    c.pts([(10, 7), (12, 5)], "F")                                        # rime nubs grown onto the edge
    c.diag(-3, -2, 7, 22, lambda d, t: ("g" if t <= 8 else "h") if t <= 9 else
           (("h" if t <= 20 else "j") if t >= 20 else ("m" if t <= 12 else ("M" if t <= 18 else "n"))))
    grip(c, -9, -4)
    c.diag(-12, -10, 13, 16, lambda d, t: "g" if t <= 13 else ("h" if t <= 15 else "j"))
    return c

def gs_mire():
    c = canvas("mire", dict(b="bronze.2", u="bronze.1", U="bronze.0"))
    def sh(d,t):
        return 'A' if t<=12 else 'B' if t<=14 else 'C' if t<=16 else 'D'
    c.diag(-1, 10, 12, 17, sh)
    c.diag(11, 11, 13, 16, sh)
    c.diag(0, 10, 17, 17, lambda d,t: 'e' if d in (3,4,8) else 'E')
    c.diag(11, 11, 16, 16, 'E')
    c.keys.update(g="ash.3", h="ash.2", j="ash.1")        # ash-steel guard (readable on night ground)
    c.diag(-3, -2, 11, 18, lambda d,t: 'g' if t<=13 else ('h' if t<=16 else 'j'))
    grip(c, -9, -4)
    c.paint([
        ".b.",
        "buU",
        "uUU",
    ], 1, 12)
    return c

def gs_deep():
    """Void steel: cold slate edge, one continuous violet fissure down the flat with two glowing nodes, two
    hooked barbs on the lit edge pointing back at the hilt, a violet tendril guard curling at both ends,
    void-orb pommel in a steel claw."""
    c = canvas("deep", dict(A="steel.2", B="steel.1", f="vio.3", F="void.2", D="vio.1",
                            t="vio.4", N="vio.3", n="vio.2", p="void.1", P="void.2", q="vio.0", k="steel.0",
                            w="steel.1", W="ink.3"))
    def sh(d, t):
        if t <= 13:
            return "A"
        if t == 14:
            return "B"
        if t == 15:
            return "B" if d >= 10 or d < 0 else ("F" if d in (3, 7) else "f")
        return "D"
    c.diag(-1, 12, 13, 16, tipcut(12, sh))
    c.pts([(8, 4), (10, 2)], "A")                       # hooked barbs on the lit edge
    c.diag(-3, -2, 10, 19, lambda d, t: "N" if t <= 12 else ("n" if t <= 16 else "q"))
    c.pts([(3, 5), (2, 4), (2, 3)], "n"); c.set(3, 2, "t")      # upper tendril curls up and back
    c.pts([(9, 12), (10, 13), (11, 13)], "n"); c.set(12, 12, "t")  # lower tendril curls down and out
    grip(c, -9, -4)
    c.paint([
        ".Pp",
        ".pqk",
        "..k",
    ], 0, 12)
    return c

def gs_belfry():
    c = canvas("belfry", dict(m="ui.3"))
    def sh(d,t):
        if t<=13: return 'A'
        if t==14: return 'B'
        if t==15: return 'h' if 1<=d<=8 else 'C'
        return 'D'
    c.diag(-1, 12, 13, 16, tipcut(12, sh))
    c.diag(-3, -2, 9, 20, lambda d,t: 'g' if t<=12 else ('h' if t<=16 else 'j'))
    c.pts([(2,5),(3,5)], 'g'); c.pts([(9,12),(10,12)], 'j')   # flared quillon ends
    grip(c, -9, -4)
    c.diag(-8, -8, 14, 15, 'h')
    # little bell pommel with a ruby clapper
    c.paint([
        ".gh",
        "ghj",
        "jej",
    ], 0, 12)
    c.clear(2,14)
    return c

def gs_resonant():
    c = canvas("resonant", dict(x="ui.3"))
    def sh(d,t):
        if t<=13: return 'A'
        if t==14: return 'B'
        if t==15: return 'C'
        return 'D'
    c.diag(-1, 12, 13, 16, tipcut(12, sh))
    c.diag(2, 2, 13, 16, 'D'); c.diag(7, 7, 13, 16, 'D')     # crystal facet seams
    c.paint([
        ".ggh.",
        "g...j",
        "h...j",
        "h...j",
        ".jjj.",
    ], 4, 5)
    c.diag(-3, -2, 11, 18, lambda d,t: 'g' if t<=12 else ('h' if t<=16 else 'j'))
    grip(c, -9, -4, 'h', 'j')
    c.diag(-12, -10, 13, 16, lambda d,t: 'A' if t<=13 else ('B' if t<=15 else 'D'))
    return c


# ================================================================================ daggers
def mirror(c: Canvas) -> Canvas:
    """Horizontal flip (the twin dagger). Shading stays upper-edge-lit, which matches the top light."""
    m = Canvas(c.keys, c.w, c.h)
    for y in range(c.h):
        for x in range(c.w):
            m.px[y][c.w - 1 - x] = c.px[y][x]
    m.no_outline = {(c.w - 1 - x, y) for x, y in c.no_outline}
    m.force_outline = {(c.w - 1 - x, y) for x, y in c.force_outline}
    return m


def layered(*layers: Canvas) -> Canvas:
    """Back-to-front composition; every layer keeps its own outline so overlaps stay separated."""
    out = layers[0].outlined()
    for lay in layers[1:]:
        out.overlay(lay.outlined())
    return out


def strip(c, d0, d1, lo, hi, f, bend=lambda d: 0):
    """Like Canvas.diag but the across-range is shifted by bend(d) (curved blades). f gets the unbent t."""
    for y in range(c.h):
        for x in range(c.w):
            d, t = x - y, x + y
            if d0 <= d <= d1:
                b = bend(d)
                if lo + b <= t <= hi + b:
                    k = f(d, t - b) if callable(f) else f
                    if k:
                        c.set(x, y, k)


def two_tone(d, t):
    return "A" if t <= 14 else "D"


# Dagger frame (front dagger, hilt bottom-left): blade d -1..12 (t 14..15), guard d -3..-2,
# grip d -7..-4, pommel d -9..-8. The twin is the horizontal mirror drawn behind it.
def dg_fields():
    """Rat-catcher knives: plain short iron blades, wooden bolster, twine-wrapped grip."""
    c = canvas("fields", dict(r="parch.3", R="parch.2"))
    strip(c, -1, 12, 14, 15, two_tone)
    strip(c, -3, -2, 12, 17, lambda d, t: "h" if t <= 14 else "j")
    strip(c, -7, -4, 14, 15, lambda d, t: "R" if d % 2 else ("r" if t == 14 else "R"))
    strip(c, -9, -8, 13, 16, lambda d, t: "g" if t <= 14 else "j")
    return layered(mirror(c), c)


def hilt(c, guard_keys="hj", wrap="wW", pommel="gj", guard_t=(12, 17), pommel_t=(13, 16)):
    """Front-dagger hilt in the shared frame (guard d -3..-2, grip d -7..-4, pommel d -9..-8)."""
    gk = guard_keys
    strip(c, -3, -2, guard_t[0], guard_t[1], lambda d, t: gk[0] if t <= 14 else gk[-1])
    strip(c, -7, -4, 14, 15, lambda d, t: wrap[1] if (d % 3 == 0 or t == 15) else wrap[0])
    strip(c, -9, -8, pommel_t[0], pommel_t[1], lambda d, t: pommel[0] if t <= 14 else pommel[-1])


def dg_rustwood():
    """Cog-spider leg blades: two jointed rust-iron segments, knuckle spur, claw tip hooked inward."""
    c = canvas("rustwood", dict(A="steel.3", B="steel.2", D="steel.1", r="bronze.2", R="bronze.1", K="bronze.0"))
    c.paint([
        "...........AB...",   # 1  claw curls back toward the centre
        ".............A..",   # 2
        "............AD..",   # 3
        "...........AD...",   # 4
        ".........rRR....",   # 5  knuckle joint
        "........ArK.....",   # 6  joint spur sticks out up-left
        "........AD......",   # 7
        ".......AD.......",   # 8
    ], 0, 1)
    hilt(c, "rK", "wW", "rK")
    return layered(mirror(c), c)


def dg_dunes():
    """Prism-scorpion stingers: sea-glass barbs hooking inward over an amber venom bulb."""
    c = canvas("dunes", dict(n="legendary.3", N="legendary.2", M="legendary.1"))
    c.paint([
        "..........AA....",   # 1  hooked sting tip
        "............A...",   # 2
        "............AD..",   # 3
        "...........AD...",   # 4
        "..........ABD...",   # 5
        ".........ABD....",   # 6
        "........nND.....",   # 7  venom bulb
        ".......nNM......",   # 8
    ], 0, 1)
    hilt(c, "nM", "wW", "gj")
    return layered(mirror(c), c)


def dg_tundra():
    """Frost-fang knives: curved ivory wolf fangs with frosted tips, blue leather grips."""
    c = canvas("tundra", dict(s="parch.5", S="parch.4", k="parch.3", K="parch.2", F="frost.1"))
    c.paint([
        "...........AA...",   # 1  frosted point curling inward
        ".............F..",   # 2
        "............sF..",   # 3
        "...........sSk..",   # 4
        "..........sSk...",   # 5
        ".........sSkK...",   # 6
        "........sSkK....",   # 7
        ".......sSK......",   # 8
    ], 0, 1)
    hilt(c, "hj", "wW", "gj")
    return layered(mirror(c), c)


def dg_mire():
    """Plague-toad krises: wavy soot blades sweating green venom, one drop about to fall."""
    c = canvas("mire", dict(p="xp.2", P="xp.1", q="xp.0", b="bronze.2", u="bronze.1"))
    c.paint([
        ".............A..",   # 1
        "............AD..",   # 2
        "............pD..",   # 3  wave crest
        "...........AP...",   # 4
        "..........AD....",   # 5
        "..........pD....",   # 6  wave crest
        ".........AP.....",   # 7
        ".......ADq......",   # 8
    ], 0, 1)
    c.set(10, 8, "P")              # venom drop hanging off the edge
    hilt(c, "bu", "wW", "bu")
    return layered(mirror(c), c)


def dg_deep():
    """Tentacle daggers: each blade is a tapering violet tendril that hooks over at the glowing tip, pale
    suckers on every other turn of the shadow side; dark steel beak guard, violet grip, void-orb pommel."""
    c = canvas("deep", dict(v="vio.3", V="vio.2", D="vio.1", s="void.2", F="void.2", p="void.1",
                            m="steel.2", n="steel.0", w="vio.2", W="vio.1", e="void.2", E="void.1"))
    c.paint([
        "............F...",   # 1  glowing tip hooks over
        ".............p..",   # 2
        "............vD..",   # 3
        "...........vs...",   # 4  sucker
        "..........vVD...",   # 5
        ".........vVs....",   # 6  sucker
        "........vVD.....",   # 7
        ".......vVs......",   # 8  sucker
    ], 0, 1)
    hilt(c, "mn", "wW", "eE")
    return layered(mirror(c), c)


def dg_belfry():
    """Hush executioner stilettos: needle-thin bright blades, small gold crosses, violet ribbon tassels."""
    c = canvas("belfry", dict(r="vio.3", R="vio.2"))
    c.paint([
        ".............A..",   # 1
        "............A...",   # 2
        "...........AD...",   # 3
        "..........AD....",   # 4
        ".........AD.....",   # 5
        "........AD......",   # 6
        "....g..AD.......",   # 7  cross-guard arm
        ".....gAD........",   # 8
    ], 0, 1)
    hilt(c, "gj", "RR", "gj", guard_t=(11, 18))
    c.pts([(1, 13), (2, 14)], "r")     # ribbon tassel off the pommel
    c.set(1, 14, "R")
    return layered(mirror(c), c)


def dg_resonant():
    """Resonant shard daggers: faceted cyan crystal blades seated in gold, crystal pommels."""
    c = canvas("resonant")
    c.paint([
        ".............A..",   # 1
        "............AB..",   # 2
        "...........ABD..",   # 3
        "..........ABCD..",   # 4  facet widens
        ".........ABCD...",   # 5
        "........ABCD....",   # 6
        ".......ABDD.....",   # 7  facet seam
        "......ABD.......",   # 8
    ], 0, 1)
    hilt(c, "gj", "hj", "AD", guard_t=(11, 18))
    return layered(mirror(c), c)


DAGGERS = {
    "fields": (dg_fields, "Rat-catcher twin knives (fields): plain iron, wooden bolsters, twine grips."),
    "rustwood": (dg_rustwood, "Cog-spider twin daggers (rustwood): jointed rust-iron leg blades with claw tips."),
    "dunes": (dg_dunes, "Scorpion-sting twin daggers (dunes): hooked sea-glass stingers over amber venom bulbs."),
    "tundra": (dg_tundra, "Frost-fang twin daggers (tundra): curved ivory fangs, frosted points, blue grips."),
    "mire": (dg_mire, "Plague-toad twin krises (mire): wavy soot blades sweating green venom."),
    "deep": (dg_deep, "Tentacle-shadow twin daggers (deep): wavy tendril blades with violet suckers."),
    "belfry": (dg_belfry, "Hush executioner stilettos (belfry): needle blades, gold crosses, violet tassels."),
    "resonant": (dg_resonant, "Resonant twin shards (resonant): faceted cyan crystal blades set in gold."),
}


# ================================================================================ sword & shield
SHIELD_ROUND = [
    "...xxxx...",
    ".xxxxxxxx.",
    ".xxxxxxxx.",
    "xxxxxxxxxx",
    "xxxxxxxxxx",
    "xxxxxxxxxx",
    "xxxxxxxxxx",
    ".xxxxxxxx.",
    ".xxxxxxxx.",
    "...xxxx...",
]
SHIELD_HEATER = [
    "xxxxxxxxx",
    "xxxxxxxxx",
    "xxxxxxxxx",
    "xxxxxxxxx",
    "xxxxxxxxx",
    "xxxxxxxxx",
    ".xxxxxxx.",
    ".xxxxxxx.",
    "..xxxxx..",
    "...xxx...",
    "....x....",
]


def shield(c, mask, x0, y0, rim, face, rim_w=1):
    """Fills a shield mask: rim ring (lit upper-left, shadow lower-right) around a two-tone face.

    rim = (light, mid, dark), face = (light, dark) split along the top-left -> bottom-right diagonal."""
    h, w = len(mask), len(mask[0])
    filled = {(x, y) for y in range(h) for x in range(w) if mask[y][x] == "x"}

    def edge(x, y, r):
        return any((x + dx, y + dy) not in filled for dx in range(-r, r + 1) for dy in range(-r, r + 1)
                   if abs(dx) + abs(dy) <= r)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    for (x, y) in filled:
        if edge(x, y, rim_w):
            k = rim[0] if (x - cx) + (y - cy) < -1 else (rim[2] if (x - cx) + (y - cy) > 1 else rim[1])
        else:
            k = face[0] if (x - cx) + (y - cy) < 0 else face[1]
        c.set(x0 + x, y0 + y, k)


def ss_sword(c, blade="ABCD", guard_keys="ghj", wrap="wW", pommel="gj", d1=11, tip=True, t0=14):
    """One-handed sword in front of the shield: blade d -1..d1 (t 14..16), guard d -3..-2, grip d -6..-4."""
    def sh(d, t):
        return blade[0] if t <= t0 else blade[1] if t == t0 + 1 else blade[3]
    c.diag(-1, d1, t0, t0 + 2, tipcut(d1, sh, t0 + 1) if tip else sh)
    guard(c, -3, -2, 11, 19, 13, 16, guard_keys)
    c.diag(-6, -4, 15, 16, lambda d, t: wrap[1] if (d % 3 == 0 or t == 16) else wrap[0])
    c.diag(-8, -7, 14, 17, lambda d, t: pommel[0] if t <= 15 else pommel[-1])


def ss_compose(shield_c, sword_c):
    return layered(shield_c, sword_c)


def ss_fields():
    """Watchman's sword and buckler: plank buckler, iron rim and boss; plain iron arming sword."""
    sh_c = canvas("fields", dict(m="steel.2", M="steel.1", n="steel.0", b="steel.3"))
    shield(sh_c, SHIELD_ROUND, 1, 1, ("m", "M", "n"), ("h", "j"))
    sh_c.paint([
        "..k.....",
        "..k..k..",
        ".....k..",
    ], 2, 3)
    sh_c.paint([
        ".bm.",
        "bmMn",
        "mMn.",
    ], 4, 4)
    sw = canvas("fields")
    ss_sword(sw, "ABBD", "hhj", "wW", "BD")
    return ss_compose(sh_c, sw)


def ss_rustwood():
    """Rust-knight sword and heater: rusted iron heater with a bronze cog boss; saw-nicked sword."""
    sh_c = canvas("rustwood", dict(m="steel.2", M="steel.1", n="steel.0", r="bronze.2", R="bronze.1", K="bronze.0",
                                   q="legendary.1"))
    shield(sh_c, SHIELD_HEATER, 1, 1, ("r", "R", "K"), ("M", "n"))
    sh_c.paint([
        "..r.r..",
        ".rrRRR.",
        "..RKR..",
        ".rRRRK.",
        "..K.K..",
    ], 2, 3)
    sh_c.pts([(2, 7), (7, 2)], "q")
    sw = canvas("rustwood", dict(A="steel.3", B="steel.2", D="steel.1", r="bronze.2", R="bronze.1", K="bronze.0"))
    ss_sword(sw, "ABBD", "rRK", "wW", "rK")
    sw.diag(6, 6, 14, 14, None)
    sw.diag(7, 7, 13, 13, "B")      # nick in the edge
    return ss_compose(sh_c, sw)


def ss_dunes():
    """Mirror-glass sword and shield: round sea-glass mirror in a bronze rim, sun glints; glass blade."""
    sh_c = canvas("dunes", dict(r="bronze.3", R="bronze.2", K="bronze.1", f="frost.2"))
    shield(sh_c, SHIELD_ROUND, 1, 1, ("r", "R", "K"), ("B", "C"))
    sh_c.paint([
        "..ff....",
        ".ff.....",
        "f....f..",
        "....f...",
    ], 2, 2)
    sw = canvas("dunes")
    ss_sword(sw, "ABCD", "ghj", "wW", "gj")
    return ss_compose(sh_c, sw)


def ss_tundra():
    """Frost-oath sword and kite: blue frost-steel kite with a white oath rune; rimed sword."""
    sh_c = canvas("tundra", dict(m="steel.3", M="steel.2", n="steel.1", b="mp.1", B2="mp.0", f="frost.2"))
    sh_c.keys["N"] = "mp.0"
    shield(sh_c, SHIELD_HEATER, 1, 1, ("m", "M", "n"), ("b", "N"))
    sh_c.paint([
        "..f..",
        "f.f.f",
        ".fff.",
        "f.f.f",
        "..f..",
    ], 3, 3)
    sw = canvas("tundra", dict(F="frost.1"))
    ss_sword(sw, "ABCD", "ghj", "wW", "gj")
    sw.diag(1, 9, 16, 16, lambda d, t: "F" if d in (3, 7) else "D")
    return ss_compose(sh_c, sw)


def ss_mire():
    """Ash guardian sword and heater: charred heater with a cracked bronze bell and ember scorch."""
    sh_c = canvas("mire", dict(m="ash.3", M="ash.2", n="ash.1", b="bronze.2", u="bronze.1", U="bronze.0",
                               s="ash.2", S="ash.1"))
    shield(sh_c, SHIELD_HEATER, 1, 1, ("m", "M", "n"), ("s", "S"))
    sh_c.paint([
        "...b...",
        "..bbu..",
        "..buU..",
        ".bu.UU.",
        ".uuUUU.",
        "...U...",
    ], 2, 2)
    sh_c.pts([(8, 7), (7, 9)], "E")
    sh_c.set(8, 8, "e")
    sw = canvas("mire")
    ss_sword(sw, "ABCD", "ghj", "wW", "gj")
    sw.diag(1, 9, 16, 16, lambda d, t: "e" if d == 5 else "E")
    return ss_compose(sh_c, sw)


def ss_deep():
    """Void-steel sword and shield: dark violet round shield in a cold steel rim, one open eye (pale
    sclera, slit pupil) clear of the sword; slate blade with a violet fissure."""
    sh_c = canvas("deep", dict(m="steel.2", M="steel.1", n="vio.0", s="vio.1", S="vio.0", v="vio.3",
                               x="void.2", y="vio.0"))
    shield(sh_c, SHIELD_ROUND, 1, 1, ("m", "M", "n"), ("s", "S"))
    sh_c.paint([
        ".vvv.",
        "vxyxv",
        ".vvv.",
    ], 2, 4)
    sw = canvas("deep", dict(A="steel.2", B="steel.1", D="vio.1", E="vio.3", e="void.2", g="steel.2",
                             h="steel.1", j="steel.0", w="vio.2", W="vio.1"))
    ss_sword(sw, "ABBD", "ghj", "wW", "eE")
    sw.diag(1, 8, 15, 15, lambda d, t: "e" if d == 5 else "E")
    sw.keys["E"] = "vio.3"
    return ss_compose(sh_c, sw)


def ss_belfry():
    """Belfry guard sword and heater: white-steel heater, gold rim, engraved gold bell crest; ruby pommel."""
    sh_c = canvas("belfry", dict(m="steel.3", M="steel.2"))
    shield(sh_c, SHIELD_HEATER, 1, 1, ("g", "h", "j"), ("m", "M"))
    sh_c.paint([
        "...g...",
        "..ghj..",
        "..ghj..",
        ".ghhjj.",
        "...e...",
    ], 2, 3)
    sw = canvas("belfry")
    ss_sword(sw, "ABCD", "ghj", "wW", "ge")
    return ss_compose(sh_c, sw)


def ss_resonant():
    """Resonant sword and shield: gold-rimmed crystal round shield with a ring-and-gem motif; crystal sword."""
    sh_c = canvas("resonant", dict(x="cyan.5"))
    shield(sh_c, SHIELD_ROUND, 1, 1, ("g", "h", "j"), ("C", "D"))
    sh_c.paint([
        ".gggh.",
        "g....j",
        "g.xA.j",
        "h.BD.j",
        "h....j",
        ".hjjj.",
    ], 3, 3)
    sw = canvas("resonant")
    ss_sword(sw, "ABCD", "ghj", "hj", "AD")
    return ss_compose(sh_c, sw)


SWORD_SHIELDS = {
    "fields": (ss_fields, "Watchman's sword and buckler (fields): plank buckler with iron boss, plain arming sword."),
    "rustwood": (ss_rustwood, "Rust-knight sword and heater (rustwood): rusted heater with bronze cog boss, nicked sword."),
    "dunes": (ss_dunes, "Mirror-glass sword and shield (dunes): round sea-glass mirror in bronze, glass blade."),
    "tundra": (ss_tundra, "Frost-oath sword and kite (tundra): blue frost-steel heater with white oath rune."),
    "mire": (ss_mire, "Ash guardian sword and heater (mire): charred heater, cracked bronze bell, ember scorch."),
    "deep": (ss_deep, "Void-steel sword and shield (deep): lightless round shield with a violet eye."),
    "belfry": (ss_belfry, "Belfry guard sword and heater (belfry): white steel, gold rim, gold bell crest, ruby."),
    "resonant": (ss_resonant, "Resonant sword and shield (resonant): gold-rimmed crystal shield with ring and gem."),
}


# ================================================================================ bows
# Vanilla bow layout (the models parent minecraft:item/bow, so in-hand poses match): the stave bulges
# into the top-left corner, the string runs top-right tip -> bottom-left tip, the arrow lies on the
# x = y diagonal with its head toward the top-left. The stave is symmetric about x = y, so only the top
# limb is placed and the left limb is its transpose (a top-lit pixel transposes to a left-lit one).
import math  # noqa: E402

# bands whose draw states are 3D models (hero_weapons.py: bow_dunes; band_weapons.py: every other band + windrunner,
# docs/ART.md 무기 3D 전파): only the 2D rest sprite is still written, as the inventory icon
HERO_BOWS = {f"bow_{b}" for b in ("fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant")}
NOCKS = [(9, 9), (10, 10), (11, 11)]     # string nock per draw state pulling_0..2
ARROW_LEN = 8


def arc_limb(r=12.5, cx=14.0):
    """Top octant of the stave: one pixel per column from the grip diagonal to the tip."""
    pts = []
    x = cx - 1
    while True:
        y = cy = cx
        y = int(math.floor(cy - math.sqrt(max(r * r - (x - cx) ** 2, 0)) + 0.5))
        if y >= x:
            break
        pts.append((int(x), y))
        x -= 1
    pts.append((int(x), int(x)))
    return pts[::-1]          # grip first, tip last


def stave(c, limb_keys, r=12.5, thick=4, inner="S"):
    """Draws both limbs. limb_keys(i, n) -> key for the i-th outer pixel from the grip (n pixels);
    the first `thick` pixels get a second, darker pixel on the inside (below / right)."""
    pts = arc_limb(r)
    n = len(pts)
    for i, (x, y) in enumerate(pts):
        k = limb_keys(i, n)
        c.set(x, y, k)
        c.set(y, x, k)
        if i < thick and i > 0:
            c.set(x, y + 1, inner)
            c.set(y + 1, x, inner)
    gx, gy = pts[0]
    return pts


def transpose_paint(c, rows, x0, y0):
    """Paints a block on the top limb and its mirror on the left limb."""
    c.paint(rows, x0, y0)
    t = [list(r) for r in rows]
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == ".":
                continue
            x, y = x0 + dx, y0 + dy
            if ch == "_":
                c.clear(y, x)
            else:
                c.set(y, x, ch)


def bow_states(make, string_key="q", arrow=("a", "b", "f", "F")):
    """Returns [base, pulling_0, pulling_1, pulling_2] canvases from make() -> (canvas, (tip_top, tip_left)).

    The string (no outline) is drawn after the stave outline; the arrow (shaft a/b, fletch f/F, head =
    band blade keys A/D) lies on x = y."""
    out = []
    for state in range(4):
        c, (t1, t2) = make()
        o = c.outlined()
        if state == 0:
            o.line(t1[0] - 1, t1[1] + 1, t2[0] + 1, t2[1] - 1, string_key)
        else:
            nx, ny = NOCKS[state - 1]
            o.line(t1[0] - 1, t1[1] + 1, nx, ny, string_key)
            o.line(nx, ny, t2[0] + 1, t2[1] - 1, string_key)
            shaft, shaft_dark, fl, fl2 = arrow
            hx, hy = nx - ARROW_LEN, ny - ARROW_LEN
            for i in range(1, ARROW_LEN - 1):
                o.set(nx - i, ny - i, shaft)
            o.set(nx - 1, ny, fl)
            o.set(nx, ny - 1, fl)
            o.set(nx, ny, fl2)
            o.set(hx + 1, hy + 1, "D")
            o.set(hx, hy, "A")
            o.set(hx + 1, hy, "A")
            o.set(hx, hy + 1, "D")
        out.append(o)
    return out


ARROW_KEYS = {"a": "wood.3", "b": "wood.1", "f": "parch.4", "F": "parch.2", "q": "ui.2"}


def bw_fields():
    """Field hunter's short bow: plain ash-wood stave, leather grip, flax string."""
    def make():
        c = canvas("fields", dict(ARROW_KEYS, A="steel.3", D="steel.1"))
        stave(c, lambda i, n: "w" if i < 2 else ("s" if i < n - 1 else "k"), r=12.5, thick=4, inner="S")
        c.pts([(4, 5), (5, 4)], "W")
        return c, ((13, 2), (2, 13))
    return bow_states(make)


def bw_rustwood():
    """Vine-iron longbow: a long stave of rust-bitten metal vine, curled bronze tendrils, wire string."""
    def make():
        c = canvas("rustwood", dict(ARROW_KEYS, A="steel.3", D="steel.1", r="bronze.3", R="bronze.2", K="bronze.1",
                                    m="steel.2", M="steel.1", q="steel.2"))
        stave(c, lambda i, n: "w" if i < 2 else ("R" if i % 3 == 0 else "m") if i < n - 1 else "r",
              r=13.5, thick=5, inner="M")
        transpose_paint(c, ["r.", ".R"], 9, 0)       # curled vine tendril off the back of each limb
        c.pts([(4, 5), (5, 4)], "W")
        return c, ((14, 2), (2, 14))
    return bow_states(make)


def bw_dunes():
    """Dune recurve: sand-gold horn stave, tips flicking out into sea-glass, cloth grip."""
    def make():
        c = canvas("dunes", dict(ARROW_KEYS, A="frost.2", D="cyan.2", y="gold.4", Y="gold.3", Z="gold.2",
                                 q="parch.3"))
        stave(c, lambda i, n: "w" if i < 2 else ("y" if i < n - 2 else "B"), r=12.5, thick=4, inner="Z")
        transpose_paint(c, ["..B", "C.."], 12, 0)     # recurve: tip flicks outward, glass nock
        c.pts([(4, 5), (5, 4)], "W")
        return c, ((13, 2), (2, 13))
    return bow_states(make)


def bw_tundra():
    """Snowfield hunting bow: bleached bone-white stave, blue fur grip, frost crystals at the nocks."""
    def make():
        c = canvas("tundra", dict(ARROW_KEYS, A="frost.2", D="steel.2", s="parch.5", S="parch.3", k="parch.2",
                                  F="frost.1", q="steel.2"))
        stave(c, lambda i, n: "w" if i < 2 else ("s" if i < n - 1 else "F"), r=12.5, thick=4, inner="S")
        transpose_paint(c, [".A", "F."], 12, 0)       # frost crystal at the nock
        c.pts([(4, 5), (5, 4)], "W")
        return c, ((13, 2), (2, 13))
    return bow_states(make)


def bw_mire():
    """Mire-keeper's longbow: charred ash stave with ember cracks, soot-grey string."""
    def make():
        c = canvas("mire", dict(ARROW_KEYS, A="steel.2", D="steel.0", s="ash.3", S="ash.1", k="ash.2",
                                q="ash.4"))
        stave(c, lambda i, n: "w" if i < 2 else ("E" if i in (4, 8) else "s") if i < n - 1 else "k",
              r=13.5, thick=5, inner="S")
        c.pts([(4, 5), (5, 4)], "W")
        c.pts([(8, 3), (3, 8)], "e")
        return c, ((14, 2), (2, 14))
    return bow_states(make)


def bw_deep():
    """Abyss tentacle bow: violet tendril stave (lit outer edge, dark inner), pale suckers along the
    inside of each limb, tendril tips curling past the nocks, glowing void string."""
    def make():
        c = canvas("deep", dict(ARROW_KEYS, A="vio.4", D="vio.2", s="vio.3", S="vio.1", k="vio.2", x="void.2",
                                q="void.2"))
        pts = stave(c, lambda i, n: "w" if i < 2 else ("s" if i < n - 1 else "e"), r=12.5, thick=5, inner="S")
        for i in (2, 4):                                  # suckers on the inner (shadow) pixel
            x, y = pts[i]
            c.set(x, y + 1, "x")
            c.set(y + 1, x, "x")
        transpose_paint(c, ["e", "s"], 14, 1)          # tendril tips curling past the nock
        c.pts([(4, 5), (5, 4)], "W")
        return c, ((13, 2), (2, 13))
    return bow_states(make)


def bw_belfry():
    """Belfry marksman bow: heavy bright-steel stave, gold caps and grip, a small gold bell under the grip."""
    def make():
        c = canvas("belfry", dict(ARROW_KEYS, A="physical.2", D="steel.1", s="steel.3", S="steel.1",
                                  q="physical.1"))
        stave(c, lambda i, n: "h" if i < 2 else ("s" if i < n - 2 else "g"), r=13.5, thick=5, inner="S")
        transpose_paint(c, ["g"], 13, 1)
        c.paint([
            "...",
            ".gh",
            "ghj",
            ".e.",
        ], 5, 4)                                        # bell hanging under the grip
        c.pts([(4, 5), (5, 4)], "j")
        return c, ((14, 2), (2, 14))
    return bow_states(make)


def bw_resonant():
    """Resonant longbow: cyan crystal limbs set in a gold grip and gold nocks, singing cyan string."""
    def make():
        c = canvas("resonant", dict(ARROW_KEYS, A="cyan.5", D="cyan.2", s="cyan.4", S="cyan.2", q="cyan.4"))
        stave(c, lambda i, n: "h" if i < 2 else ("A" if i == 4 else "s") if i < n - 1 else "g",
              r=13.5, thick=5, inner="S")
        transpose_paint(c, ["g."], 13, 1)
        c.pts([(4, 5), (5, 4)], "j")
        c.pts([(3, 3)], "g")
        return c, ((14, 2), (2, 14))
    return bow_states(make)


BOWS = {
    "fields": (bw_fields, "Field hunter's short bow (fields): plain ash-wood stave, leather grip, flax string."),
    "rustwood": (bw_rustwood, "Vine-iron longbow (rustwood): rust-bitten metal vine stave with curled tendrils."),
    "dunes": (bw_dunes, "Dune recurve (dunes): sand-gold stave flicking out into sea-glass tips."),
    "tundra": (bw_tundra, "Snowfield hunting bow (tundra): bone-white stave, blue fur grip, frost at the nocks."),
    "mire": (bw_mire, "Mire-keeper's longbow (mire): charred ash stave with ember cracks."),
    "deep": (bw_deep, "Abyss tentacle bow (deep): wavy tendril stave, violet suckers, glowing tendril string."),
    "belfry": (bw_belfry, "Belfry marksman bow (belfry): bright steel stave, gold caps, little bell under the grip."),
    "resonant": (bw_resonant, "Resonant longbow (resonant): cyan crystal limbs in gold, singing cyan string."),
}


GREATSWORDS = {
    "fields": (gs_fields, "Settler's greatsword (fields): broad plain iron blade, wooden crossbar, leather grip, iron cap."),
    "rustwood": (gs_rustwood, "Rust-iron greatsword (rustwood): saw-toothed spine, rust blooms, bolted bronze guard, wood grip."),
    "dunes": (gs_dunes, "Glass-edge greatsword (dunes): sea-glass blade with a split sun glint, sandstone crescent guard, amber bead."),
    "tundra": (gs_tundra, "Frost-steel greatsword (tundra): rime creeping up the edge, ice shards on blade and guard, blue wrap."),
    "mire": (gs_mire, "Ashen executioner (mire): broad square-ended soot blade, ember edge, charred grip, little ash-bell pommel."),
    "deep": (gs_deep, "Void-steel greatsword (deep): lightless blade with a violet fissure, hooked barb, tendril guard."),
    "belfry": (gs_belfry, "Belfry warden greatsword (belfry): bright steel, gold fuller, flared gold quillons, bell pommel with ruby."),
    "resonant": (gs_resonant, "Resonant greatsword (resonant): faceted cyan crystal blade through a gold ring halo, crystal pommel."),
}


# ================================================================================ legendary icons
# Flat 16x16 inventory icons of the 3D legendaries (weapons_legendary.py) - the item definitions show
# them in GUI contexts only. Same frame as the band items but drawn larger, so they out-rank them.
def ic_first_toll():
    """First Toll icon: broad steel blade split by a glowing cyan crack stapled with gold, cracked gold
    bell guard (mouth toward the hand), leather grip, gold pommel with a cyan gem."""
    c = Canvas(dict(A="physical.2", B="steel.3", C="steel.2", D="steel.1", r="cyan.4", y="gold.4",
                    g="gold.5", h="gold.4", j="gold.2", k="gold.1", w="leather.2", W="leather.1",
                    c="cyan.5", n="cyan.3"))

    def sh(d, t):
        if t <= 13:
            return "A"
        if t == 14:
            return "B"
        if t == 15:
            return "r" if 0 <= d <= 9 else "C"
        return "D"
    c.diag(-1, 13, 13, 16, tipcut(13, sh))
    c.diag(3, 3, 14, 16, "y")                         # gold staples across the crack
    c.diag(7, 7, 14, 16, "y")
    for d, lo, hi in ((-2, 12, 17), (-3, 11, 18), (-4, 10, 19)):     # the bell, mouth toward the hand
        c.diag(d, d, lo, hi, lambda dd, t: "g" if t <= lo + 1 else ("h" if t <= 15 else ("j" if t < hi else "k")))
    c.diag(-3, -3, 16, 16, "k")                       # its crack
    grip(c, -9, -5)
    c.diag(-12, -10, 13, 16, lambda d, t: "c" if (d == -11 and t in (14, 15)) else ("h" if t <= 13 else "j"))
    return c


def ic_frozen_vow():
    """Frozen Vow icon (r11, the 3D re-made as a sword left in a snowfield): cold steel blade with an ice fuller,
    a lumpy ice crust on the lit edge by the guard (no evenly spaced spikes), frost on the blade root, a snow cap on
    the iced quillon, icicles under the guard, blue grip, seal-crystal pommel."""
    c = Canvas(dict(A="steel.3", B="steel.2", C="steel.1", D="steel.0", f="frost.2", F="frost.1",
                    G="frost.0", m="steel.3", M="steel.2", n="steel.1", w="mp.1", W="mp.0", S="holy.2"))
    c.diag(-1, 13, 13, 16, tipcut(13, lambda d, t: "A" if t <= 13 else ("B" if t == 14 else
                                                       ("F" if (t == 15 and 0 <= d <= 9) else ("C" if t == 15 else "D")))))
    c.diag(-3, -2, 9, 20, lambda d, t: "m" if t <= 12 else ("M" if t <= 16 else "n"))
    c.pts([(2, 6), (2, 7), (3, 7)], "f")              # icicles hanging off the guard ends
    c.pts([(8, 12), (9, 12)], "F")
    c.set(8, 13, "G")
    grip(c, -9, -4)
    c.paint([".f.",
             "fFG",
             ".G."], 0, 12)
    # ice crust on the lit edge, heaviest at the guard, thinning a third of the way up
    c.paint(["....F",
             "..Ff.",
             "FFf..",
             "fF..."], 5, 3)
    c.set(10, 2, "F")
    # frost creeping up the blade root
    c.pts([(6, 7), (7, 6)], "f")
    c.pts([(7, 7), (8, 6), (8, 5)], "F")
    c.set(8, 8, "G")
    # rime on the other edge, low
    c.set(10, 7, "F")
    # snow on the iced quillon and a thin line on the other one
    c.pts([(3, 5), (4, 5), (2, 5)], "S")
    c.set(9, 10, "S")
    return c


def ic_bellsplitter():
    """Bellsplitter icon: a cleaver of bell bronze widening to a broken top, rolled gold lip on the
    lower edge, a white-gold crack leaking light, blackened iron guard, gold clapper pommel."""
    c = Canvas(dict(a="bronze.3", b="bronze.2", c="bronze.1", d="bronze.0", i="gold.4", j="gold.2",
                    l="holy.2", q="holy.0", m="steel.2", M="steel.1", N="steel.0", g="gold.5", h="gold.4",
                    w="ink.4", W="ink.3", v="set.1"))

    def sh(d, t):
        hi = 16 + (1 if d >= 5 else 0)
        lo = 13 - (1 if d >= 6 else 0)
        if not lo <= t <= hi:
            return None
        if d >= 12 and t not in (13, 15):            # broken, jagged top
            return None
        if t == hi:
            return "j"
        if t == hi - 1:
            return "i"                                # rolled lip
        if t == lo:
            return "a"
        if d in (4, 5, 9, 10) and t <= hi - 2:
            return "v"                                # verdigris in the incised bell rings
        return "b" if t <= 14 else "c"
    c.diag(-1, 13, 11, 17, sh)
    for x, y in ((6, 8), (7, 6), (8, 6), (9, 4), (10, 4), (11, 2)):   # the crack
        c.set(x, y, "l")
    c.pts([(7, 7), (9, 5), (11, 3)], "q")
    c.diag(-3, -2, 10, 19, lambda d, t: "m" if t <= 12 else ("M" if t <= 17 else "N"))
    c.pts([(4, 7), (8, 10)], "h")                     # gold rivets
    grip(c, -9, -4)
    c.paint(["gh",
             "hj"], 1, 12)                            # clapper pommel
    return c


def stave16(c, hw, key, cc=14, R=12.0):
    """2-px stave on the arc of the 3D bows (weapons_legendary.limb_frame), scaled to 16 px."""
    import weapons_legendary as L
    for y in range(c.h):
        for x in range(c.w):
            f = L.limb_frame(x, y, c=cc, R=R)
            if f and f[0] <= 1.0 and abs(f[1]) <= hw(f[0]):
                k = key(*f)
                if k:
                    c.set(x, y, k)


def ic_bow(c, string="q"):
    o = c.outlined()
    o.line(13, 3, 3, 13, string)
    return o


def ic_whisper_of_wind():
    """Whisper of the Wind icon: ivory stave, gold grip and gust curls at the tips, white feathers,
    green ribbon at the grip."""
    c = Canvas(dict(k="parch.5", s="parch.4", S="parch.2", g="gold.4", G="gold.2", H="parch.1",
                    f="physical.2", F="physical.0", r="uncommon.2", R="uncommon.1", q="parch.3"))
    stave16(c, lambda u: 1.3 if u < 0.15 else 1.0,
            lambda u, s, side: ("g" if s > 0 else "G") if u < 0.15 else
            ("H" if abs(u - 0.55) < 0.05 and s <= 0 else ("k" if s > 0.1 else ("s" if s > -0.6 else "S"))))
    transpose_paint(c, ["gg",
                        ".G"], 14, 0)                  # gust curls
    transpose_paint(c, ["f",
                        "F"], 14, 3)                   # feathers under the tips
    c.paint(["r.",
             "Rr",
             ".R"], 7, 7)                              # ribbon
    return ic_bow(c)


def ic_glass_tear():
    """Glass Tear icon: sea-glass limbs veined with lightning, forked tips, teardrop crystal under the
    sand-cloth grip."""
    c = Canvas(dict(k="frost.2", s="cyan.4", S="cyan.2", L="lightning.1", w="parch.3", W="parch.2",
                    t="mp.3", T="mp.2", U="mp.1", q="frost.1"))
    stave16(c, lambda u: 1.3 if u < 0.15 else 1.0,
            lambda u, s, side: ("w" if s > 0 else "W") if u < 0.15 else
            ("L" if (abs(u - 0.45) < 0.05 or abs(u - 0.75) < 0.05) and s > 0 else ("k" if s > 0.4 else ("s" if s > -0.4 else "S"))))
    transpose_paint(c, ["k.k",
                        ".k."], 13, 0)                 # forked crystal tips
    c.paint([".t",
             "tT",
             "TU"], 7, 8)                              # the tear
    return ic_bow(c)


def ic_silent_volley():
    """Silent Volley icon: black lacquer stave with a violet inlay, steel blade tips, gold closed eye
    at the grip."""
    c = Canvas(dict(k="ash.3", s="ash.2", S="ash.1", v="vio.3", m="steel.3", M="steel.2",
                    g="gold.4", w="vio.1", W="vio.0", q="vio.2"))
    stave16(c, lambda u: 1.3 if u < 0.15 else 1.0,
            lambda u, s, side: ("w" if s > 0 else "W") if u < 0.15 else
            (("m" if s > 0 else "M") if u > 0.82 else ("v" if s > 0.3 and 0.3 < u < 0.75 else ("s" if s > -0.4 else "S"))))
    transpose_paint(c, ["mM"], 14, 1)                  # blades drawn out past the tips
    c.pts([(4, 4)], "g")                               # the closed eye on the grip
    c.pts([(3, 5), (5, 3)], "g")
    return ic_bow(c)


ICONS = {
    "first_toll": (ic_first_toll, "First Toll inventory icon (legendary greatsword; 3D model weapon/first_toll)."),
    "frozen_vow": (ic_frozen_vow, "Frozen Vow inventory icon (legendary greatsword; 3D model weapon/frozen_vow)."),
    "bellsplitter": (ic_bellsplitter, "Bellsplitter inventory icon (legendary greatsword; 3D model weapon/bellsplitter)."),
    "whisper_of_wind": (ic_whisper_of_wind, "Whisper of the Wind inventory icon (legendary bow; 3D model)."),
    "glass_tear": (ic_glass_tear, "Glass Tear inventory icon (legendary bow; 3D model)."),
    "silent_volley": (ic_silent_volley, "Silent Volley inventory icon (legendary bow; 3D model)."),
}


# ================================================================================ set weapons
def set_bellwarden_oath():
    """Bellwarden's oath greatsword (set bellwarden_oath): broad steel blade with a teal enamel oath
    line down the fuller, bronze guard whose quillons droop like a bell's shoulders, a small cracked
    bell hung at the cross, teal-wrapped grip, gold pommel ring around a teal set stone."""
    c = Canvas(dict(A="physical.2", B="steel.3", C="steel.2", D="steel.1", e="set.3", E="set.2",
                    g="bronze.3", h="bronze.2", j="bronze.1", k="bronze.0", w="set.1", W="set.0",
                    y="gold.4", Y="gold.2", n="set.2"))

    def sh(d, t):
        if t <= 13:
            return "A"
        if t == 14:
            return "B"
        if t == 15:
            return ("e" if d in (1, 8) else "E") if 1 <= d <= 8 else "C"
        return "D"
    c.diag(-1, 13, 13, 16, tipcut(13, sh))
    c.diag(-3, -2, 9, 20, lambda d, t: "g" if t <= 12 else ("h" if t <= 16 else "j"))
    c.pts([(2, 7), (9, 12)], "j")                     # drooping quillon ends
    c.paint(["gh",
             "hk"], 7, 9)                             # little bell at the cross
    grip(c, -9, -4)
    c.paint([".y.",
             "ynY",
             ".Y."], 0, 12)
    return c


def bw_windrunner():
    """Windrunner longbow (set windrunner): long recurved stave of dark yew in teal-dyed leather, teal
    wind-streamers knotted under both tips, a feather charm at the grip."""
    def make():
        c = Canvas(dict(ARROW_KEYS, A="steel.3", D="steel.1", s="wood.2", S="wood.1", k="wood.0",
                        w="set.2", W="set.1", e="set.3", E="set.1", f="physical.2", F="physical.0", q="parch.3"))
        stave(c, lambda i, n: "w" if i < 2 else ("w" if i == 6 else ("s" if i < n - 1 else "k")),
              r=13.5, thick=5, inner="S")
        transpose_paint(c, ["eE"], 14, 2)             # streamers under the tips
        transpose_paint(c, ["s"], 14, 1)              # recurve flick
        c.pts([(4, 5), (5, 4)], "W")
        c.paint(["f.",
                 "fF"], 6, 6)                         # feather charm hanging from the grip
        return c, ((14, 2), (2, 14))
    return bow_states(make)


def write(name, c: Canvas, comment):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.yml").write_text(c.outlined().sprite_yaml(comment), encoding="utf-8")
    return c


def write_raw(name, c: Canvas, comment):
    """Writes an already-outlined canvas (bows: the string and arrow must stay outline-free)."""
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.yml").write_text(c.sprite_yaml(comment), encoding="utf-8")


def main():
    for band, (fn, comment) in GREATSWORDS.items():
        write(f"greatsword_{band}", fn(), comment)
    for band, (fn, comment) in DAGGERS.items():
        write(f"daggers_{band}", fn(), comment)
    for band, (fn, comment) in SWORD_SHIELDS.items():
        write(f"sword_shield_{band}", fn(), comment)
    for name, (fn, comment) in ICONS.items():
        c = fn()
        (write_raw if c.get(0, 0) is not None or name in ("whisper_of_wind", "glass_tear", "silent_volley")
         else write)(name, c, comment)
    write("bellwarden_oath_weapon", set_bellwarden_oath(),
          "Bellwarden's oath greatsword (set bellwarden_oath): teal enamel oath fuller, bronze bell-shoulder guard.")
    states = bw_windrunner()
    comment = "Windrunner longbow (set windrunner): dark yew in teal leather, teal wind-streamers under the tips."
    write_raw("windrunner_weapon", states[0], comment)      # draw states: 3D (band_weapons.py)
    for band, (fn, comment) in BOWS.items():
        states = fn()
        write_raw(f"bow_{band}", states[0], comment)
        if f"bow_{band}" in HERO_BOWS:
            continue        # hero 3D bow (hero_weapons.py) draws its own states; the 2D rest sprite stays as icon source
        for n in range(3):
            write_raw(f"bow_{band}_pulling_{n}", states[n + 1], comment + f" Draw state {n}.")
    print(f"wrote sprites to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
