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
    # r12 (feedback 4, "the sword is still held unnaturally upright"): world ~68 deg read as a sword stood straight
    # up out of a hanging arm, the wrist bent back. One rule now: the blade leaves the fist along the arm's swing
    # plane and leans well forward of vertical. A greatsword is carried heavy, low: the tip ~10 deg below the
    # horizontal in front of the legs (world angle = elev + 18), the long grip and pommel behind the fist; 0.74
    # keeps the tip off the ground through the walk swing (+-20 deg) and only brushes it at the sprint extreme.
    "greatsword": ("edge", -28, 0, 0.74),
    # the shield is strapped to the forearm in third person (tp variant models, forearm_shield below) and the
    # left hand spins the item 180 deg about the blade so the shield stays on the outer side
    # r12: 15 deg (world ~33, ~57 deg forward of vertical) - a relaxed one-hand hold along the arm (feedback 4)
    "sword_shield": ("edge", 15, 0, 0.6, "spin"),
    # the knotted second kris hangs from the pommel: at 20 deg (world ~38) it trails back-down from the fist
    "daggers": ("edge", 20, 0, 0.6),
    # haft forward, hook rising in the vertical plane with the barbed inner edge toward the holder (pull cut),
    # chain falls down-back from the pommel ring
    "chain_sickle": ("edge", -12, 0, 0.6),
    # whip (adv critic 2, issue 3): the stock is a short one-hand grip, held like the sword of sword and shield -
    # through the fist, 33 deg above the horizontal along the arm's swing plane - and the thong hangs plumb from it
    # (band_c.THONG is drawn for this angle) instead of standing up in an S beside the forearm
    "whip": ("edge", 15, 0, 0.6),
    "staff": ("fist",), "bellstaff": ("fist",), "bellhammer": ("fist",),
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
# its long axis kept following the blade (30 deg off the arm, the lower edge under the fist). r11 turned the parts
# about model X towards the forearm, which left the shield face flat on the outer side of the arm: from the front and
# the back (the two most common views) it was a 1 px sliver, gone at 10 blocks and while walking (vanguard critic r2).
# r12: the shield is carried like a real strapped shield, its face turned ~45 deg about the forearm towards the front
# (outward-forward), so people in front see the face and people behind see the strapped back, both at ~0.7 of the
# side width (fix1: 35 deg left the tall deep almond a sliver from the front). Element boxes take one rotation each, so the plate is first given an exact quarter turn about model X
# (baked into the box coordinates, faces moved round with it) and then one element rotation; the combination closest
# to (face = outward-forward, top = up the forearm) is searched per hand. Placement: no shield texel inside the arm
# box (|y| over the arm depth -> outside its outer face), centred front-to-back on the arm, up the forearm.
# The shield cannot move to the other arm: a display transform rides on the holding arm (walking and swinging
# would carry it through the body); an off-hand display-only copy would need per-viewer equipment packets (see
# docs/ART.md "검과 방패 3인칭").
SHIELD_FOREARM = {"inner": 2.1, "y": -2.0, "z": 5.0, "face": 45.0, "scale": 1.12}
MAX_ELEMENT_ROT = 45.0
ARM_BOX = {"x": (-2.0, 2.0), "y": (-4.0, 0.0)}      # item space of the holding arm (px), FIST at its centre line


def _is_shield(e):
    nm = e.get("name", "")
    return e["from"][0] >= 9.0 or "strap" in nm or "buckle" in nm


def _rx(deg, v):
    a = math.radians(deg)
    c, s_ = math.cos(a), math.sin(a)
    return (v[0], c * v[1] - s_ * v[2], s_ * v[1] + c * v[2])


def _axis_m(axis, deg):
    return _axis_rot({"x": (1.0, 0.0, 0.0), "y": (0.0, 1.0, 0.0), "z": (0.0, 0.0, 1.0)}[axis], deg)


def _apply(M, v):
    return [sum(M[i][j] * v[j] for j in range(3)) for i in range(3)]


def _quarter(e, q, c):
    """Bake a quarter turn ``q`` (+-90 / 180, about model X through ``c``) into box ``e``: centre and extents move,
    the faces move round with it (+90: up -> south -> down -> north -> up; east/west turn in place)."""
    if not q:
        return
    for _ in range(int(abs(q) // 90)):
        step = 90.0 if q > 0 else -90.0
        f, t_ = e["from"], e["to"]
        bc = [(f[i] + t_[i]) / 2 for i in range(3)]
        nb = _rx(step, [bc[i] - c[i] for i in range(3)])
        nb = [nb[i] + c[i] for i in range(3)]
        half = [(t_[i] - f[i]) / 2 for i in range(3)]
        half = [half[0], half[2], half[1]]
        e["from"] = [nb[i] - half[i] for i in range(3)]
        e["to"] = [nb[i] + half[i] for i in range(3)]
        ring = ["up", "south", "down", "north"] if step > 0 else ["up", "north", "down", "south"]
        nf = {}
        for k, v in e.get("faces", {}).items():
            if k in ring:
                nf[ring[(ring.index(k) + 1) % 4]] = v
            else:
                v = dict(v)
                turn = 90 if (step > 0) == (k == "east") else 270
                v["rotation"] = (v.get("rotation", 0) + turn) % 360
                if not v["rotation"]:
                    v.pop("rotation")
                nf[k] = v
        e["faces"] = nf


def _corners(e):
    f, t_ = e["from"], e["to"]
    pts = [[(f, t_)[i >> k & 1][k] for k in range(3)] for i in range(8)]
    r = e.get("rotation")
    if r:
        M = _axis_m(r["axis"], r["angle"])
        o = r["origin"]
        pts = [[a + b for a, b in zip(_apply(M, [p[i] - o[i] for i in range(3)]), o)] for p in pts]
    return pts


def _shield_pose(A):
    """(quarter turn, axis, angle) whose plate face (model +X) and top (model +Y) land closest to outward-forward
    and up the forearm in the arm frame; A maps model directions to arm directions."""
    a = math.radians(SHIELD_FOREARM["face"])
    n_t, up_t = (math.cos(a), math.sin(a), 0.0), (0.0, 0.0, 1.0)

    def ang(u, v):
        d = sum(x * y for x, y in zip(u, v)) / math.sqrt(sum(x * x for x in u) * sum(y * y for y in v))
        return math.degrees(math.acos(max(-1.0, min(1.0, d))))
    best = None
    for q in (0, 90, -90, 180):
        Q = _axis_m("x", q)
        for axis in "xyz":
            for k in range(-90, 91):
                th = k * 0.5
                D = _mul(A, _mul(_axis_m(axis, th), Q))
                cost = 2.0 * ang(_apply(D, (1.0, 0.0, 0.0)), n_t) + ang(_apply(D, (0.0, 1.0, 0.0)), up_t)
                if best is None or cost < best[0] - 1e-9:
                    best = (cost, q, axis, th)
    return best[1:]


def forearm_shield(model_json, family, hand):
    """Copy of a built model json with the shield strapped to the forearm for ``hand`` ('r'/'l'), its face turned
    towards the front (r12, see SHIELD_FOREARM)."""
    # the variant is drawn with the item's own display entry (items.py context_models), so read it back
    entry = model_json["display"]["thirdperson_lefthand" if hand == "l" else "thirdperson_righthand"]
    R = _mat(*entry["rotation"])
    s = entry["scale"][0]
    T = entry["translation"]
    mirror = -1.0 if hand == "l" else 1.0
    # model -> outward/up frame of the holding arm (+x outward for both hands; the left entry is applied as S R S in
    # the left arm's space, see third_person): q = T + R s M (p - 8), M = diag(mirror, 1, 1)
    Mm = [[mirror, 0, 0], [0, 1, 0], [0, 0, 1]]
    A = _mul(R, Mm)
    At = [[A[j][i] for j in range(3)] for i in range(3)]

    def to_arm(p):
        w = _apply(A, [s * (p[i] - 8.0) for i in range(3)])
        return [T[i] + w[i] for i in range(3)]
    q, axis, th = _shield_pose(A)
    m = copy.deepcopy(model_json)
    parts = [e for e in m["elements"] if _is_shield(e)]
    lo = [min(e["from"][i] for e in parts) for i in range(3)]
    hi = [max(e["to"][i] for e in parts) for i in range(3)]
    c = [(lo[i] + hi[i]) / 2 for i in range(3)]
    k = SHIELD_FOREARM["scale"]
    for e in parts:
        # the strapped shield is a little larger than the one drawn beside the sword (reads at 10 blocks)
        e["from"] = [c[i] + (e["from"][i] - c[i]) * k for i in range(3)]
        e["to"] = [c[i] + (e["to"][i] - c[i]) * k for i in range(3)]
        r = e.get("rotation")
        if r:
            r["origin"] = [c[i] + (r["origin"][i] - c[i]) * k for i in range(3)]
            # one rotation per element: decorative 45-degree fillers (octagonal bosses) give theirs up and lie
            # axis-aligned inside their main box
            e.pop("rotation")
        _quarter(e, q, c)
        if th:
            e["rotation"] = {"angle": th, "axis": axis, "origin": list(c)}
    # place: centre front-to-back and up the forearm, then push out until no texel is inside the arm box
    pts = [to_arm(p) for e in parts for p in _corners(e)]
    cy = (min(p[1] for p in pts) + max(p[1] for p in pts)) / 2
    cz = (min(p[2] for p in pts) + max(p[2] for p in pts)) / 2
    dy, dz = SHIELD_FOREARM["y"] - cy, SHIELD_FOREARM["z"] - cz
    y0, y1 = ARM_BOX["y"]
    need = 0.0
    for p in pts:
        y = p[1] + dy
        if y0 - 0.25 < y < y1 + 0.25:
            need = max(need, SHIELD_FOREARM["inner"] - p[0])
        else:
            need = max(need, ARM_BOX["x"][0] + 0.5 - p[0])
    d_arm = [need, dy, dz]
    d = [v / s for v in _apply(At, d_arm)]
    for e in parts:
        e["from"] = [round(e["from"][i] + d[i], 4) for i in range(3)]
        e["to"] = [round(e["to"][i] + d[i], 4) for i in range(3)]
        if "rotation" in e:
            e["rotation"]["origin"] = [round(e["rotation"]["origin"][i] + d[i], 4) for i in range(3)]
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
    # first person (adv critic 2): the S stood up the right edge and hooked over at the top - a shepherd's crook. Now
    # the stock points into the screen, up and a little inward (yaw 12, pitch 55 deg about the screen's x) and the
    # thong is turned 30 deg about the stock so it falls down and outward to the lower right instead of edge-on
    "whip": {"hands": ((20, 45, 0), (0, 4, 1.5), 0.6, (-50.258, -22.693, 10.638), (0, 2.75, 0), 0.3),
             "rest": (0.4, (0, 90, -30), 0.38, 0.55)},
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
