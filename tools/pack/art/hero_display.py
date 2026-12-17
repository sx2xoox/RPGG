"""Display transforms of the hero weapons (hand, ground, frame, head), per family.

Base poses come from the batch B / C transforms calibrated in the 26.4 client for models that stand up +Y
with the grip at (8, 4, 8) (weapons_b_models.STAFF_DISPLAY etc.). ``place`` keeps each pose but moves the
model so its own hold point lands where (8, 4, 8) was: translation += R * S * ((8, 4, 8) - hold).
"""
from __future__ import annotations

import copy
import math

G = (8.0, 4.0, 8.0)


def _rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = [[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]
    Y = [[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]
    Z = [[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]

    def mul(m, n):
        return [[sum(m[i][k] * n[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(X, Y), Z)


def pose(rot, tr, s):
    return {"rotation": list(rot), "translation": list(tr), "scale": [s, s, s]}


def hands(tp_rot, tp_tr, tp_s, fp_rot, fp_tr, fp_s):
    """Right-hand poses + mirrored left-hand poses (y and z rotation negated, like vanilla)."""
    m = lambda r: [r[0], -r[1], -r[2]]
    return {
        "thirdperson_righthand": pose(tp_rot, tp_tr, tp_s),
        "thirdperson_lefthand": pose(m(tp_rot), tp_tr, tp_s),
        "firstperson_righthand": pose(fp_rot, fp_tr, fp_s),
        "firstperson_lefthand": pose(m(fp_rot), fp_tr, fp_s),
    }


def place(display, hold, contexts=("thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand",
                                    "firstperson_lefthand")):
    out = copy.deepcopy(display)
    d = [G[i] - hold[i] for i in range(3)]
    for ctx in contexts:
        if ctx not in out:
            continue
        tr = out[ctx]
        R = _rot(*tr["rotation"])
        s = tr["scale"][0]
        delta = [sum(R[i][j] * d[j] for j in range(3)) * s for i in range(3)]
        tr["translation"] = [round(tr["translation"][i] + delta[i], 3) for i in range(3)]
    return out


def rest(ground_s, gui_rot, gui_s, fixed_s, head_s=0.8, ground_rot=(0, 0, 90)):
    return {
        "ground": pose(ground_rot, (0, 2, 0), ground_s),
        "gui": pose(gui_rot, (0, 0, 0), gui_s),
        "fixed": pose(gui_rot, (0, 0, 0), fixed_s),
        "head": pose((0, 90, 0), (0, 4, 0), head_s),
    }


def display_for(family, hold):
    """Full display block for a hero weapon of ``family`` held at model point ``hold``."""
    P = PRESETS[family]
    d = hands(*P["hands"])
    d = place(d, hold)
    d.update(rest(*P["rest"]))
    return d


# family -> hands(tp_rot, tp_tr, tp_s, fp_rot, fp_tr, fp_s), rest(ground_s, gui_rot, gui_s, fixed_s)
# Calibrated in the 26.4 client (build/screens/hero/r3, r4): in hand the camera sees the -X (west) faces, +X
# points away from the player (the shield's blue face shows to people in front); +Y is the blade direction,
# tilted up from "forward" by the z rotation (0 = straight ahead like a lance, 90 = upright).
# Sizes: first person keeps the whole weapon inside the lower right quarter of the screen; third person
# ~1.2-1.6 blocks for long weapons; on the ground the longest side ~1 block.
PRESETS = {
    "greatsword": {"hands": ((0, 90, 35), (0, 3, 1), 0.55, (0, 90, -25), (0, 1.5, 0), 0.3), "rest": (0.36, (0, 90, -45), 0.42, 0.6)},
    "sword_shield": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (0, 90, -25), (0, 2, 0), 0.36), "rest": (0.45, (0, 90, -45), 0.5, 0.7)},
    "daggers": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (0, 90, -25), (0, 3.5, 0), 0.5), "rest": (0.45, (0, 90, -45), 0.6, 0.8)},
    "staff": {"hands": ((0, 90, 45), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 1, 0), 0.36), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellstaff": {"hands": ((0, 90, 45), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 1, 0), 0.36), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellhammer": {"hands": ((0, 90, 35), (0, 3, 1), 0.55, (0, 90, -20), (0, 0.5, 0), 0.3), "rest": (0.4, (0, 90, -45), 0.45, 0.65)},
    "tome": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 90, -15), (0, 6, 0), 0.32), "rest": (0.5, (0, 90, 0), 0.75, 0.9)},
    # whip third person: the plaited S lies in one plane, so the plain (0, 90, 20) pose showed it edge-on as a
    # stiff rod from the side (r5). (20, 45, 0) = the same pose spun -45 deg about the thong's own axis
    # (Ry(90) Rz(20) Ry(-45)): the curve reads from the front and from the side.
    "whip": {"hands": ((20, 45, 0), (0, 4, 1.5), 0.6, (0, 90, -15), (0, 2.5, 0), 0.3), "rest": (0.4, (0, 90, -30), 0.38, 0.55)},
    "chain_sickle": {"hands": ((0, 90, 10), (0, 3, 1), 0.6, (0, 90, -15), (0, 3, 0), 0.38), "rest": (0.45, (0, 90, -30), 0.45, 0.65)},
    "war_fan": {"hands": ((0, 90, 90), (0, 2, 1), 0.45, (0, 90, -10), (0, 3, 0), 0.3), "rest": (0.45, (0, 90, 0), 0.5, 0.7)},
    "twin_fans": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 90, -10), (0, 3, 0), 0.3), "rest": (0.45, (0, 90, 0), 0.55, 0.75)},
}


def bow_display(hold, fp_s=0.42, tp_s=0.8, gui_s=0.72):
    """Bows keep the vanilla-bow layout (XY plane, grip at (4, 11.5)) and batch A's calibrated BOW_DISPLAY,
    rescaled about the grip so the hero bow (19 x 21 units, larger than a 16 px sprite) sits like the others."""
    from weapons_a_3d import BOW_DISPLAY, rescaled
    d = rescaled(BOW_DISPLAY, hold, {"firstperson_righthand": fp_s, "thirdperson_righthand": tp_s})
    for ctx, sc in (("gui", gui_s), ("fixed", gui_s), ("ground", 0.4)):
        d[ctx] = dict(d[ctx], scale=[sc, sc, sc])
    return d
