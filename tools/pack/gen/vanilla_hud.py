"""Vanilla HUD overrides (assets/minecraft/textures/gui/sprites/...).

* Hearts, food, armor and air are replaced by fully transparent 9x9 sprites: the plugin draws its
  own HP/MP HUD. Vehicle (mount) hearts stay vanilla-visible on purpose.
* Experience bar: restyled ink trough with ten engraved segments and a hue-shifted green fill.
  It stays visible and shows RPG level progress (the plugin drives the vanilla XP value).
* Boss bars: WHITE is fully transparent (both background and progress) because the top HUD line is
  a WHITE boss bar used only for its title. Every other color is restyled for real boss HP. The
  notched_* overlays are restyled as engraved grooves. The top HUD bar must use overlay PROGRESS
  (notched overlays would otherwise be visible).
* Jump bar (mounts) restyled to match.
"""
from __future__ import annotations

from PIL import Image

from .draw import Canvas

W, H = 182, 5
SPR = "assets/minecraft/textures/gui/sprites"

HIDDEN = (
    ["hud/heart/" + n for n in (
        "container", "container_blinking", "container_hardcore", "container_hardcore_blinking",
        "full", "full_blinking", "half", "half_blinking",
        "hardcore_full", "hardcore_full_blinking", "hardcore_half", "hardcore_half_blinking",
        "absorbing_full", "absorbing_full_blinking", "absorbing_half", "absorbing_half_blinking",
        "absorbing_hardcore_full", "absorbing_hardcore_full_blinking", "absorbing_hardcore_half",
        "absorbing_hardcore_half_blinking",
        "frozen_full", "frozen_full_blinking", "frozen_half", "frozen_half_blinking",
        "frozen_hardcore_full", "frozen_hardcore_full_blinking", "frozen_hardcore_half",
        "frozen_hardcore_half_blinking",
        "poisoned_full", "poisoned_full_blinking", "poisoned_half", "poisoned_half_blinking",
        "poisoned_hardcore_full", "poisoned_hardcore_full_blinking", "poisoned_hardcore_half",
        "poisoned_hardcore_half_blinking",
        "withered_full", "withered_full_blinking", "withered_half", "withered_half_blinking",
        "withered_hardcore_full", "withered_hardcore_full_blinking", "withered_hardcore_half",
        "withered_hardcore_half_blinking",
    )]
    + ["hud/" + n for n in (
        "food_empty", "food_empty_hunger", "food_full", "food_full_hunger", "food_half", "food_half_hunger",
        "armor_empty", "armor_full", "armor_half",
        "air", "air_bursting", "air_empty",
    )]
)

# fill ramps: (top highlight, body, lower body, bottom shade) - hue shifted per ramp
FILLS = {
    "xp":     ["xp.3", "xp.2", "xp.1", "xp.0"],
    "red":    ["hp.3", "hp.2", "hp.1", "hp.0"],
    "pink":   ["mythic.3", "mythic.2", "mythic.1", "mythic.0"],
    "blue":   ["mp.3", "mp.2", "mp.1", "mp.0"],
    "green":  ["uncommon.3", "uncommon.2", "uncommon.1", "uncommon.0"],
    "yellow": ["gold.5", "gold.4", "gold.3", "gold.1"],
    "purple": ["vio.4", "vio.3", "vio.2", "vio.1"],
    "jump":   ["cyan.5", "cyan.4", "cyan.3", "cyan.1"],
    "cooldown": ["ui.2", "ui.1", "ink.6", "ink.4"],
}


def segment_columns(n: int) -> list[int]:
    """Groove x positions dividing the 180 px interior (x = 1..180) into n equal segments."""
    return [1 + round(180 * k / n) for k in range(1, n)]


def trough(pal, segments: int = 0, caps: bool = True) -> Image.Image:
    """Recessed ink trough: dark outline, inner top shadow, faint lit bottom lip, gold end posts."""
    cv = Canvas(W, H, pal)
    cv.hline(1, W - 2, 0, "ink.1")
    cv.hline(1, W - 2, 4, "ink.1")
    cv.vline(0, 1, 3, "ink.1")
    cv.vline(W - 1, 1, 3, "ink.1")
    cv.hline(1, W - 2, 1, "ink.0")      # shadow cast by the top rim (light from top-left)
    cv.hline(1, W - 2, 2, "ink.2")
    cv.hline(1, W - 2, 3, "ink.3")      # bottom lip catches the light
    cv.vline(1, 1, 3, "ink.0")          # left inner wall in shadow
    for x in segment_columns(segments) if segments else []:
        cv.vline(x, 1, 2, "ink.1")
        cv.px(x, 3, "ink.2")
    if caps:
        # gold end posts (trim accent): lit on the left post, shaded on the right post
        cv.vline(0, 1, 3, "gold.3")
        cv.px(0, 1, "gold.4")
        cv.vline(W - 1, 1, 3, "gold.1")
        cv.px(W - 1, 3, "gold.0")
    return cv.image()


def fill(pal, ramp: list[str], segments: int = 0) -> Image.Image:
    cv = Canvas(W, H, pal)
    hi, body, low, shade = ramp
    cv.hline(1, W - 2, 1, hi)
    cv.hline(1, W - 2, 2, body)
    cv.hline(1, W - 2, 3, low)
    cv.px(1, 1, body)                   # soften the lit corner
    for x in segment_columns(segments) if segments else []:
        cv.vline(x, 1, 2, low)
        cv.px(x, 3, shade)
    return cv.image()


def notches(pal, n: int, on_fill: bool) -> Image.Image:
    cv = Canvas(W, H, pal)
    for x in segment_columns(n):
        if on_fill:
            cv.vline(x, 1, 3, "ink.0", 150)
        else:
            cv.vline(x, 1, 2, "ink.1")
            cv.px(x, 3, "ink.2")
    return cv.image()


# XP level number: the client draws it centred at y = H - 35 (rows H-36..H-28 with its 1 px black outline),
# so its bottom two rows land on the top rim of the bar (H-29..H-25). A centred notch (x 79..102 in bar
# space, wide enough for "999" + outline) drops the rim two rows there: the number sits in the notch,
# clear of the green fill, and the bar reads as one shape around it.
NOTCH = (79, 102)


def notch_trough(img: Image.Image, pal) -> Image.Image:
    cv = Canvas(W, H, pal)
    cv.a[:] = __import__("numpy").array(img.convert("RGBA"))
    x0, x1 = NOTCH
    cv.a[0:2, x0:x1 + 1] = 0
    cv.hline(x0 + 1, x1 - 1, 2, "ink.1")               # notch floor = new top rim
    cv.hline(x0 + 1, x1 - 1, 3, "ink.3")
    for x in (x0, x1):
        cv.vline(x, 0, 2, "ink.1")                      # notch walls
    cv.px(x0, 0, "gold.3")                              # gold shoulder studs (light from top-left)
    cv.px(x1, 0, "gold.1")
    return cv.image()


def notch_fill(img: Image.Image) -> Image.Image:
    import numpy as np
    a = np.array(img.convert("RGBA"))
    x0, x1 = NOTCH
    a[0:3, x0:x1 + 1] = 0                               # fill only on row 3 inside the notch
    return Image.fromarray(a, "RGBA")


def generate(ctx):
    pal = ctx.palette
    blank9 = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    for name in HIDDEN:
        ctx.put_png(f"{SPR}/{name}.png", blank9)

    bg_xp = notch_trough(trough(pal, segments=10), pal)
    fg_xp = notch_fill(fill(pal, FILLS["xp"], segments=10))
    ctx.put_png(f"{SPR}/hud/experience_bar_background.png", bg_xp)
    ctx.put_png(f"{SPR}/hud/experience_bar_progress.png", fg_xp)
    # 26.4 swaps the XP bar for the locator bar when waypoints (other players) are in range; the level number is
    # still drawn over it, so it gets the same notched trough (unsegmented: the waypoint dots carry the info).
    # Dots and arrows stay vanilla: they are white masks the client tints per waypoint colour.
    # full-width 182x5 art; nine-slice with the vanilla borders so a different draw width still keeps the caps
    ctx.put_png(f"{SPR}/hud/locator_bar_background.png", notch_trough(trough(pal, segments=0), pal),
                {"gui": {"scaling": {"type": "nine_slice", "width": 182, "height": 5,
                                     "border": {"left": 5, "right": 5, "top": 1, "bottom": 1}}}})
    ctx.add_preview("vanilla_hud", "experience_bar", bg_xp, progress=fg_xp)

    plain = trough(pal)
    ctx.put_png(f"{SPR}/hud/jump_bar_background.png", plain)
    ctx.put_png(f"{SPR}/hud/jump_bar_progress.png", fill(pal, FILLS["jump"]))
    ctx.put_png(f"{SPR}/hud/jump_bar_cooldown.png", fill(pal, FILLS["cooldown"]))
    ctx.add_preview("vanilla_hud", "jump_bar", plain, progress=fill(pal, FILLS["jump"]))

    blank_bar = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ctx.put_png(f"{SPR}/boss_bar/white_background.png", blank_bar)
    ctx.put_png(f"{SPR}/boss_bar/white_progress.png", blank_bar)
    for color in ("red", "pink", "blue", "green", "yellow", "purple"):
        fg = fill(pal, FILLS[color])
        ctx.put_png(f"{SPR}/boss_bar/{color}_background.png", plain)
        ctx.put_png(f"{SPR}/boss_bar/{color}_progress.png", fg)
        ctx.add_preview("vanilla_hud", f"boss_bar/{color}", plain, progress=fg)
    for n in (6, 10, 12, 20):
        ctx.put_png(f"{SPR}/boss_bar/notched_{n}_background.png", notches(pal, n, False))
        ctx.put_png(f"{SPR}/boss_bar/notched_{n}_progress.png", notches(pal, n, True))
    ctx.add_preview("vanilla_hud", "boss_bar/red+notched_10", plain, progress=fill(pal, FILLS["red"]),
                    overlay_bg=notches(pal, 10, False), overlay_fg=notches(pal, 10, True))
