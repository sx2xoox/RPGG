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


def display_for(family, hold, grip_top=None):
    """Full display block for a hero weapon of ``family`` held at model point ``hold``. ``grip_top`` (model y of
    the top of the grip, i.e. the underside of the guard; ``grip_top_of(model)``) lets third person close the fist
    right under the guard for the families in GUARD_FIST instead of on the shared family hold point."""
    P = PRESETS[family]
    d = hands(*P["hands"])
    d = place(d, hold)
    tp = THIRD_PERSON.get(family)
    if tp:
        d.update(third_person(tp, tp_hold(family, hold, grip_top), P["hands"]))
    d.update(rest(*P["rest"]))
    return d


def grip_top_of(model):
    """Top (model y) of the boxes named grip/wrap/handle of a built-up HModel, or None."""
    ys = [b.to[1] for b in getattr(model, "boxes", ()) if any(k in (b.name or "") for k in ("grip", "wrap", "handle"))]
    return max(ys) if ys else None


def tp_hold(family, hold, grip_top):
    """Third-person hold point: for GUARD_FIST families the grip point whose fist front face (the grip leaves the
    fist through the arm's front face, 2 px in front of FIST, i.e. 2 / cos(elev) px along the grip) touches the
    underside of the guard - the fist closes on the grip right below the guard whatever the band's grip length."""
    spec = THIRD_PERSON.get(family)
    if grip_top is None or family not in GUARD_FIST or not spec or spec[0] != "edge":
        return hold
    elev, s = spec[1], spec[3]
    chord = 2.0 / math.cos(math.radians(elev)) / s
    return (hold[0], round(grip_top - chord - GUARD_FIST[family], 3), hold[2])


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
    # r11 (weapon visual fixes): 30 deg at 0.6 read as a one-handed sword at 10 blocks (edge-on from the front it was
    # a body-high stick). A greatsword is carried heavy: blade upright (world ~68 deg, the tip just above the head in
    # front of the shoulder line), 0.78 (hip to above the head; the long two-hand grip and pommel show below the
    # fist), fist right under the guard (GUARD_FIST). Edge forward, flat sideways as before.
    "greatsword": ("edge", 50, 0, 0.78),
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


# families whose third-person fist closes right under the guard (tp_hold): the extra gap (model units) between the
# fist front and the guard underside. One-handed swords and daggers keep the grip-centre hold (their grip is about
# one fist long, so the fist covers it from guard to pommel anyway).
GUARD_FIST = {"greatsword": 0.25}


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


# sword_shield third person: the fist holds the sword grip and the shield is strapped to the forearm, in a
# third-person-only variant model (items.py context_models). r9 only slid the shield parts outward and up the arm, so
# its long axis kept following the blade (30 deg off the arm, the lower edge under the fist). r11: the shield parts
# are turned about model X towards the forearm (60 deg would be exact; element rotations stop at 45, so 45 - the
# shield hangs 15 deg off the arm, close enough to read as strapped along it) and placed so the strap side lies on
# the outer face of the forearm, the shield centred front-to-back on the arm and up the forearm (item space, px).
# The shield cannot move to the other arm: a display transform rides on the holding arm (walking and swinging
# would carry it through the body); an off-hand display-only copy would need per-viewer equipment packets (see
# docs/ART.md "검과 방패 3인칭").
SHIELD_FOREARM = {"inner": 2.05, "y": -2.0, "z": 5.0}
MAX_ELEMENT_ROT = 45.0


def _is_shield(e):
    nm = e.get("name", "")
    return e["from"][0] >= 9.0 or "strap" in nm or "buckle" in nm


def _rx(deg, v):
    a = math.radians(deg)
    c, s_ = math.cos(a), math.sin(a)
    return (v[0], c * v[1] - s_ * v[2], s_ * v[1] + c * v[2])


def forearm_shield(model_json, family, hand):
    """Copy of a built model json with the shield turned along and strapped to the forearm for ``hand`` ('r'/'l')."""
    # the variant is drawn with the item's own display entry (items.py context_models), so read it back
    entry = model_json["display"]["thirdperson_lefthand" if hand == "l" else "thirdperson_righthand"]
    R = _mat(*entry["rotation"])
    s = entry["scale"][0]
    T = entry["translation"]
    mirror = -1.0 if hand == "l" else 1.0
    # model -> outward/up frame of the holding arm (+x outward for both hands; the left entry is applied as S R S in
    # the left arm's space, see third_person): q = T + R s M (p - 8), M = diag(mirror, 1, 1)
    Rt = [[R[j][i] for j in range(3)] for i in range(3)]

    def to_model(q):
        w = [sum(Rt[i][j] * (q[j] - T[j]) for j in range(3)) / s for i in range(3)]
        return (8.0 + mirror * w[0], 8.0 + w[1], 8.0 + w[2])
    fore = [Rt[i][2] for i in range(3)]                       # forearm (+z of the arm) in model space
    phi = math.degrees(math.atan2(fore[2], fore[1]))
    phi = max(-MAX_ELEMENT_ROT, min(MAX_ELEMENT_ROT, phi))
    m = copy.deepcopy(model_json)
    parts = [e for e in m["elements"] if _is_shield(e)]
    lo = [min(e["from"][i] for e in parts) for i in range(3)]
    hi = [max(e["to"][i] for e in parts) for i in range(3)]
    c = [(lo[i] + hi[i]) / 2 for i in range(3)]
    tgt = to_model((SHIELD_FOREARM["inner"], SHIELD_FOREARM["y"], SHIELD_FOREARM["z"]))
    d = (8.0 + SHIELD_FOREARM["inner"] / s - lo[0], tgt[1] - c[1], tgt[2] - c[2])
    for e in parts:
        f, t_ = e["from"], e["to"]
        r = e.get("rotation") or {}
        a = r.get("angle", 0.0) if r.get("axis") == "x" else 0.0
        if r.get("angle") and r.get("axis") != "x":
            raise ValueError(f"shield part {e.get('name')} rotates about {r.get('axis')}; only x can be combined")
        o = r.get("origin", c) if a else c
        # turn the part by phi about the shield centre: R_(a+phi)(p - o) + o + shift, shift = R_phi(o - c) + c - o
        ro = _rx(phi, [o[i] - c[i] for i in range(3)])
        shift = [ro[i] + c[i] - o[i] + d[i] for i in range(3)]
        ang = a + phi
        f2 = [f[i] + shift[i] for i in range(3)]
        t2 = [t_[i] + shift[i] for i in range(3)]
        o2 = [o[i] + shift[i] for i in range(3)]
        if abs(ang) > MAX_ELEMENT_ROT + 1e-6:
            # out of range (an already turned part: cog teeth, rings): take a quarter turn about the origin into the
            # box itself - its centre moves a quarter turn, its y/z extents swap, the faces move round with it
            # (+90: up -> south -> down -> north -> up, east/west turn in place) - and keep the remaining angle
            q = 90.0 if ang > 0 else -90.0
            bc = [(f2[i] + t2[i]) / 2 for i in range(3)]
            nb = _rx(q, [bc[i] - o2[i] for i in range(3)])
            nb = [nb[i] + o2[i] for i in range(3)]
            half = [(t2[i] - f2[i]) / 2 for i in range(3)]
            half = [half[0], half[2], half[1]]
            f2 = [nb[i] - half[i] for i in range(3)]
            t2 = [nb[i] + half[i] for i in range(3)]
            ring = ["up", "south", "down", "north"] if q > 0 else ["up", "north", "down", "south"]
            fc = e.get("faces", {})
            nf = {}
            for k, v in fc.items():
                if k in ring:
                    nf[ring[(ring.index(k) + 1) % 4]] = v
                else:
                    v = dict(v)
                    turn = 90 if (q > 0) == (k == "east") else 270
                    v["rotation"] = (v.get("rotation", 0) + turn) % 360
                    if not v["rotation"]:
                        v.pop("rotation")
                    nf[k] = v
            e["faces"] = nf
            ang -= q
        e["from"] = [round(v, 4) for v in f2]
        e["to"] = [round(v, 4) for v in t2]
        if abs(ang) > 1e-6:
            e["rotation"] = {"angle": round(ang, 3), "axis": "x", "origin": [round(v, 4) for v in o2]}
        else:
            e.pop("rotation", None)
    return m


# family -> hands(tp_rot, tp_tr, tp_s, fp_rot, fp_tr, fp_s), rest(ground_s, gui_rot, gui_s, fixed_s)
# Calibrated in the 26.4 client (build/screens/hero/r3, r4): in hand the camera sees the -X (west) faces, +X
# points away from the player (the shield's blue face shows to people in front); +Y is the blade direction,
# tilted up from "forward" by the z rotation (0 = straight ahead like a lance, 90 = upright).
# Sizes: first person keeps the whole weapon inside the lower right quarter of the screen; third person
# ~1.2-1.6 blocks for long weapons; on the ground the longest side ~1 block.
# First person r11 (one rule for every family, 1280x720 / FOV 70): the hand point sits on screen at ~(0.82 W,
# 0.90-0.96 H) - the fist is in view, only a two-hand grip or a staff runs out at the bottom edge; long weapons
# (greatsword, staffs, whip, sword and shield, bellhammer) reach ~0.42-0.47 H, compact ones (daggers, chain sickle,
# fans) ~0.55-0.6 H. The fans were the outliers (0.3: the fan ~310 px wide, the handle cut by the edge) -> 0.24/0.25.
PRESETS = {
    "greatsword": {"hands": ((0, 90, 35), (0, 3, 1), 0.55, (0, 90, -25), (0, 2.25, 0), 0.29), "rest": (0.36, (0, 90, -45), 0.42, 0.6)},
    "sword_shield": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (0, 90, -25), (0, 2.5, 0), 0.34), "rest": (0.45, (0, 90, -45), 0.5, 0.7)},
    "daggers": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (0, 90, -25), (0, 3.5, 0), 0.5), "rest": (0.45, (0, 90, -45), 0.6, 0.8)},
    "staff": {"hands": ((0, 90, 45), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 2.25, 0), 0.34), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellstaff": {"hands": ((0, 90, 45), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 2.25, 0), 0.34), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellhammer": {"hands": ((0, 90, 35), (0, 3, 1), 0.55, (0, 90, -20), (0, 2.0, 0), 0.28), "rest": (0.4, (0, 90, -45), 0.45, 0.65)},
    "tome": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 90, -15), (0, 6, 0), 0.32), "rest": (0.5, (0, 90, 0), 0.75, 0.9)},
    # whip third person: the plaited S lies in one plane, so the plain (0, 90, 20) pose showed it edge-on as a
    # stiff rod from the side (r5). (20, 45, 0) = the same pose spun -45 deg about the thong's own axis
    # (Ry(90) Rz(20) Ry(-45)): the curve reads from the front and from the side.
    "whip": {"hands": ((20, 45, 0), (0, 4, 1.5), 0.6, (0, 90, -15), (0, 2.75, 0), 0.28), "rest": (0.4, (0, 90, -30), 0.38, 0.55)},
    "chain_sickle": {"hands": ((0, 90, 10), (0, 3, 1), 0.6, (0, 90, -15), (0, 3.5, 0), 0.4), "rest": (0.45, (0, 90, -30), 0.45, 0.65)},
    "war_fan": {"hands": ((0, 90, 90), (0, 2, 1), 0.45, (0, 90, -10), (0, 2.9, 0), 0.24), "rest": (0.45, (0, 90, 0), 0.5, 0.7)},
    "twin_fans": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 90, -10), (0, 3, 0), 0.25), "rest": (0.45, (0, 90, 0), 0.55, 0.75)},
}


def bow_display(hold, fp_s=0.42, tp_s=0.8, gui_s=0.72):
    """Bows keep the vanilla-bow layout (XY plane, grip at (4, 11.5)) and batch A's calibrated BOW_DISPLAY,
    rescaled about the grip so the hero bow (19 x 21 units, larger than a 16 px sprite) sits like the others."""
    from weapons_a_3d import BOW_DISPLAY, rescaled
    d = rescaled(BOW_DISPLAY, hold, {"firstperson_righthand": fp_s, "thirdperson_righthand": tp_s})
    for ctx, sc in (("gui", gui_s), ("fixed", gui_s), ("ground", 0.4)):
        d[ctx] = dict(d[ctx], scale=[sc, sc, sc])
    return d
