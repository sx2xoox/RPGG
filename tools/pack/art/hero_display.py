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
    tp = THIRD_PERSON.get(family)
    if tp:
        d.update(third_person(tp, hold, P["hands"]))
    d.update(rest(*P["rest"]))
    return d


# ---------------------------------------------------------------------------- third person (r7, user feedback)
# docs/feedback/weapons_hold.md: in third person the fist held the guard (the grip and pommel hung below the
# hand) and blades showed their broad face to the front. Measured with the vanilla chain (ItemInHandLayer:
# arm -> Rx(-90) Ry(180) translate(1/16, 2/16, -10/16)), third-person item space is: +X = away from the body
# (outward), +Y = forward, +Z = up the arm toward the shoulder; the item origin is the bottom front edge of the
# arm, so the fist centre is FIST = (0, -2, 1.5) px. G (8, 4, 8) above landed ~3 px in front of / 2 px under it.
# Two kinds of fix, third person only (first person, gui, ground and frames keep their reviewed values):
#   ("edge", elev, lean, scale): blades. Model +Y (blade) points forward and up by ``elev`` degrees in item space
#       (the arm itself is pitched ~18 deg forward, so the world angle is elev + 18); the broad faces (model +-X)
#       face sideways, so the edge faces forward and the blade cuts along the swing; model +X faces outward.
#       ``lean`` tips the tip outward (degrees) so an upright blade clears the head.
#   ("fist",): the reviewed rotation and scale, only moved so the hold point sits in the fist.
FIST = (0.0, -2.0, 1.5)
THIRD_PERSON = {
    # r10 (feedback 3, "hold the sword a bit lower, it does not match the hand angle"): 45 deg + 6 deg outward lean
    # stood the blade far off the line of the fist (guard in front of the hand, grip + pommel hanging ~4 px under it,
    # blade leaning away from the vertical arm). 30 deg: the grip runs through the fist (guard at its front face,
    # pommel just out at the lower back), world ~48 deg, no lean (the blade stays parallel to the arm from the
    # front); still well above the old r5 lance angle
    "greatsword": ("edge", 30, 0, 0.6),
    # the shield is strapped to the forearm in third person (tp variant models, forearm_shield below) and the
    # left hand spins the item 180 deg about the blade so the shield stays on the outer side
    "sword_shield": ("edge", 30, 0, 0.6, "spin"),
    # the knotted second kris hangs from the pommel: at 25 deg it trails back-down from the fist
    "daggers": ("edge", 25, 0, 0.6),
    # haft forward, hook rising in the vertical plane with the barbed inner edge toward the holder (pull cut),
    # chain falls down-back from the pommel ring
    "chain_sickle": ("edge", -12, 0, 0.6),
    "staff": ("fist",), "bellstaff": ("fist",), "bellhammer": ("fist",), "whip": ("fist",),
    # tome, war_fan, twin_fans keep the reviewed pose: their face is the design and a fist-centred plane would
    # cut through the forearm (the grip already sits just in front of the knuckles)
}


def _mat(rx, ry, rz):
    return _rot(rx, ry, rz)


def _euler_xyz(R):
    """R = Rx(a) Ry(b) Rz(c) (column vectors) -> (a, b, c) degrees."""
    b = math.asin(max(-1.0, min(1.0, R[0][2])))
    if abs(math.cos(b)) > 1e-6:
        a = math.atan2(-R[1][2], R[2][2])
        c = math.atan2(-R[0][1], R[0][0])
    else:
        a, c = math.atan2(R[2][1], R[1][1]), 0.0
    return [round(math.degrees(v), 3) for v in (a, b, c)]


def _axis_rot(axis, deg):
    x, y, z = axis
    t = math.radians(deg)
    c, s, C = math.cos(t), math.sin(t), 1 - math.cos(t)
    return [[c + x * x * C, x * y * C - z * s, x * z * C + y * s],
            [y * x * C + z * s, c + y * y * C, y * z * C - x * s],
            [z * x * C - y * s, z * y * C + x * s, c + z * z * C]]


def _mul(m, n):
    return [[sum(m[i][k] * n[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def _land(rot, s, hold):
    """translation (px) that puts model point ``hold`` on FIST for rotation ``rot`` and scale ``s``."""
    R = _mat(*rot)
    v = [s * (hold[i] - 8.0) for i in range(3)]
    return [round(FIST[i] - sum(R[i][j] * v[j] for j in range(3)), 3) for i in range(3)]


def _tp_rot(spec, hands_preset):
    if spec[0] == "edge":
        _, elev, lean, s = spec[:4]
        R = _axis_rot((1.0, 0.0, 0.0), elev)                       # model +Y -> (0, cos e, sin e), +X stays +X
        if lean:
            R = _mul(_axis_rot((0.0, 1.0, 0.0), lean), R)          # roll about forward: tip outward (+X)
        return R, s
    return _mat(*hands_preset[0]), hands_preset[2]


def _spun(spec):
    return spec[0] == "edge" and len(spec) > 4 and spec[4] == "spin"


def third_person(spec, hold, hands_preset):
    R, s = _tp_rot(spec, hands_preset)
    rot = _euler_xyz(R)
    right = pose(rot, _land(rot, s, hold), s)
    # Left hand (r8, build/screens/weapon3d/hold_r8 off-hand shots): ItemTransform applies the lefthand entry as
    # S*T*S (S = x mirror: y/z rotation and x translation negated) in the left arm's item space, where +X points
    # INTO the body. The old entry (y/z pre-negated) therefore gave the right hand's rotation unmirrored: the
    # greatsword tips crossed over the head, the bellstaff gallows and whip curls swung inward. The same entry as
    # the right hand gives the mirrored pose (model X-asymmetry inward, Z-asymmetry outward: right for every
    # family whose ornament slot is +-Z). "spin" families carry their asymmetry on +X (sword_shield: the shield),
    # so the left hand also spins the item 180 deg about the blade: model +X faces outward again.
    if _spun(spec):
        lrot = _euler_xyz(_mul(R, _mat(0, 180, 0)))
        left = pose(lrot, _land(lrot, s, hold), s)
    else:
        left = dict(right)
    return {"thirdperson_righthand": right, "thirdperson_lefthand": left}


# sword_shield third person: the fist holds the sword grip and the shield is strapped to the forearm, so the
# shield parts (model x >= 9 plus straps/buckles) move outward and up the arm in a third-person-only variant
# model (items.py context_models). Item-space delta per hand, px: outward 1.5, up the arm 3.
SHIELD_FOREARM = (1.5, 3.0)


def _is_shield(e):
    nm = e.get("name", "")
    return e["from"][0] >= 9.0 or "strap" in nm or "buckle" in nm


def forearm_shield(model_json, family, hand):
    """Copy of a built model json with the shield moved to the forearm for ``hand`` ('r' or 'l')."""
    import copy
    spec = THIRD_PERSON[family]
    R, s = _tp_rot(spec, PRESETS[family]["hands"])
    out_px, up_px = SHIELD_FOREARM
    if hand == "l" and _spun(spec):
        R = _mul(R, _mat(0, 180, 0))
    # model delta = R^T d / s. The left entry is applied as S*R*S in the left arm's space, where outward is -X:
    # (S R S)^T (-out, 0, up) = S R^T (out, 0, up), i.e. the right-hand formula with model x negated
    d = (out_px, 0.0, up_px)
    v = [sum(R[j][i] * d[j] for j in range(3)) / s for i in range(3)]
    if hand == "l":
        v[0] = -v[0]
    m = copy.deepcopy(model_json)
    for e in m["elements"]:
        if not _is_shield(e):
            continue
        e["from"] = [round(e["from"][i] + v[i], 4) for i in range(3)]
        e["to"] = [round(e["to"][i] + v[i], 4) for i in range(3)]
        if e.get("rotation"):
            o = e["rotation"]["origin"]
            e["rotation"]["origin"] = [round(o[i] + v[i], 4) for i in range(3)]
    return m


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
