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
    if family in FIRST_PERSON:
        d.update(first_person(FIRST_PERSON[family], hold))
    d.update(rest(*P["rest"]))
    return d


# ---------------------------------------------------------------------------- first person: the vanilla sword's hold
# User feedback (2026-12-23): "in first person the sword is held a little oddly, compare it with the vanilla sword".
# item/handheld (rotation 0, -90, 25; translation 1.13, 3.2, 1.13; scale 0.68) stands the blade 70 degrees up with its
# tip leaning 20 degrees TOWARDS the eye, flat sideways, edge forward; the fist is at VANILLA_FIST. The earlier rule
# ("same world direction as third person") leaned the blade 50 degrees away from the eye: foreshortened to a stub that
# pointed at the crosshair. family -> (tilt toward the eye, outward lean, spin about the grip, scale, shift of the fist)
STRIKE_HOLD = (20, 0, 0, 0.5, (0, 0, 0))      # whip strike poses in first person: stock like a vanilla sword
VANILLA_FIST = (1.13, -0.87, -0.35)
FIRST_PERSON = {
    "greatsword": (20, 0, 0, 0.36, (-0.6, 0, 0)),
    "sword_shield": (20, 0, 0, 0.46, (0, 0, 0)),
    "daggers": (20, 0, 0, 0.46, (0, 0, 0)),
}


def first_person(spec, hold):
    tilt, lean, spin, s, shift = spec
    R = _mul(_axis_rot((1.0, 0.0, 0.0), tilt), _axis_rot((0.0, 1.0, 0.0), spin))
    if lean:
        R = _mul(_axis_rot((0.0, 0.0, 1.0), -lean), R)
    rot = _euler_xyz(R)
    at = [VANILLA_FIST[i] + shift[i] for i in range(3)]
    p = pose(rot, _land(rot, s, hold, at), s)
    return {"firstperson_righthand": p, "firstperson_lefthand": dict(p)}      # the client mirrors the left entry itself


def grip_top_of(model):
    """Top (model y) of the boxes named grip/wrap/handle of a built-up HModel, or None."""
    ys = [b.to[1] for b in getattr(model, "boxes", ()) if any(k in (b.name or "") for k in ("grip", "wrap", "handle"))]
    return max(ys) if ys else None


TP_HOLD_Y = {"chain_sickle": -2.0}


def tp_hold(family, hold, grip_top):
    """Third-person hold point: for GUARD_FIST families the grip point whose fist front face (the grip leaves the
    fist through the arm's front face, 2 px in front of FIST, i.e. 2 / cos(elev) px along the grip) touches the
    underside of the guard - the fist closes on the grip right below the guard whatever the band's grip length.
    TP_HOLD_Y families grip a fixed model y in third person instead of the shared hold point (r14 reaudit:
    the chain sickle was gripped mid-haft, the fans at their pivot with the grip dangling below the fist)."""
    if family in TP_HOLD_Y:
        return (hold[0], TP_HOLD_Y[family], hold[2])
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
#   ("edge", elev, lean, scale[, spin]): blades. Model +Y (blade) points forward and up by ``elev`` degrees in
#       item space (the arm itself is pitched ~18 deg forward, so the world angle is elev + 18); the broad faces
#       (model +-X) face sideways, so the edge faces forward and the blade cuts along the swing; model +X faces
#       outward. ``lean`` tips the tip outward (degrees) so an upright blade clears the head. ``spin`` (degrees,
#       optional) rolls the model about its own +Y axis first: for the chain sickle and whip, whose working part
#       (hook / thong) lies in the model YZ plane, it turns that plane part-way toward the front so the hook arc
#       and thong curve read from the front instead of vanishing edge-on against the forearm (r14 reaudit).
#       A trailing "spin" string instead means the left hand also flips 180 deg about the blade (sword_shield).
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
    # fix2 (vanguard critic 2, issue 5) dropped the tip ~24 deg below the horizontal (elev -42) for weight.
    # r13 (user feedback 5, weapons_hold.md: no drooping setups): a tip below the horizontal is banned in both
    # first and third person. elev 12 (world ~30, lean 6 outward so the long blade clears the head/leg line):
    # forward-leaning and low like the one-hand sword, but the tip stays above the horizontal.
    "greatsword": ("edge", 20, 4, 0.74),  # r14 reaudit: elev 12 read as a horizontal lance at the hip from the side; world 38
    # fix2: the main hand draws the sword alone (<id>_blade); the shield is a separate off-hand display item
    # (offhand_shield below). The left-hand spin keeps the edge orientation the reviewed sword had.
    # r12: 15 deg (world ~33, ~57 deg forward of vertical) - a relaxed one-hand hold along the arm (feedback 4)
    "sword_shield": ("edge", 26, 8, 0.62, "spin"),  # r14: elev 15 was a sliver at the hip from the front; world 44, less lean
    # the knotted second kris hangs from the pommel: at 20 deg (world ~38) it trails back-down from the fist
    "daggers": ("edge", 30, 8, 0.68),  # r14: elev 20 hid the upper dagger behind the forearm; world 48, less lean
    # haft forward, hook rising in the vertical plane with the barbed inner edge toward the holder (pull cut),
    # chain falls down-back from the pommel ring
    "chain_sickle": ("edge", 24, 10, 0.66, 40),  # r14: elev 8 / no spin = invisible from the front, hook draped over the forearm from the side, fist mid-haft. Haft world 42, spin 40 turns the hook plane outward, fist near the butt (TP_HOLD_Y), chain sags down-in beside the leg
    # whip (adv critic 2, issue 3): the stock is a short one-hand grip, held like the sword of sword and shield -
    # through the fist, 33 deg above the horizontal along the arm's swing plane - and the thong hangs plumb from it
    # (band_c.THONG is drawn for this angle) instead of standing up in an S beside the forearm
    "whip": ("edge", 15, 12, 0.56, 25),  # r14: lean 18 / 0.64 was never regenerated into the models (they kept 0.6 / no lean, a cane dragging on the ground); spin 25 opens the thong to the front, 0.56 lifts the tip off the ground. Stock world 33 keeps band_c.THONG plumb
    "staff": ("fist",), "bellstaff": ("fist",), "bellhammer": ("fist",),
    # r14 reaudit: tome and the fans also land their hold point in the fist (their reviewed rotation already
    # faces the plate forward, width outward, top up the arm), tilted top-forward ("fist", tilt, forward px)
    # so the plate clears the forearm instead of hiding behind it, TP_HOLD_Y puts the fist on the fan grip
    # below the pivot. Before, the preset translation left the book hanging below the fist by its top edge
    # and the fans gripped at the pivot, grip dangling along the thigh.
    "tome": ("fist", 18, 1.5), "war_fan": ("fist", 28, 1.0), "twin_fans": ("fist", 28, 1.0),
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


def _land(rot, s, hold, at=FIST):
    """translation (px) that puts model point ``hold`` on ``at`` for rotation ``rot`` and scale ``s``."""
    R = _mat(*rot)
    v = [s * (hold[i] - 8.0) for i in range(3)]
    return [round(at[i] - sum(R[i][j] * v[j] for j in range(3)), 3) for i in range(3)]


def _tp_rot(spec, hands_preset):
    if spec[0] == "edge":
        _, elev, lean, s = spec[:4]
        R = _axis_rot((1.0, 0.0, 0.0), elev)                       # model +Y -> (0, cos e, sin e), +X stays +X
        if len(spec) > 4 and isinstance(spec[4], (int, float)):
            R = _mul(R, _axis_rot((0.0, 1.0, 0.0), spec[4]))       # spin about the grip axis (hook / thong plane)
        if lean:
            R = _mul(_axis_rot((0.0, 1.0, 0.0), lean), R)          # roll about forward: tip outward (+X)
        return R, s
    R = _mat(*hands_preset[0])
    if len(spec) > 1 and spec[1]:
        R = _mul(_axis_rot((1.0, 0.0, 0.0), -spec[1]), R)          # plate top tips forward, off the forearm
    return R, hands_preset[2]


def _spun(spec):
    return spec[0] == "edge" and "spin" in spec[4:]


def third_person(spec, hold, hands_preset):
    R, s = _tp_rot(spec, hands_preset)
    rot = _euler_xyz(R)
    tr = _land(rot, s, hold)
    if spec[0] == "fist" and len(spec) > 2 and spec[2]:
        tr = [tr[0], round(tr[1] + spec[2], 3), tr[2]]              # plate in front of the knuckles
    right = pose(rot, tr, s)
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


# sword_shield (vanguard fix2, reviewer: "nobody carries a sword and a shield on the same forearm"): r9-r12 baked the
# shield into a third-person variant of the main-hand model, strapped to the SWORD forearm, with the left arm hanging
# empty. Now the item is split in two models drawn from the same atlas:
#   <id>_blade    the sword alone; the main-hand item draws it in every hand context (context_models), the full
#                 sword-and-shield model stays for the icon, the ground and item frames.
#   <id>_offhand  the shield alone, a separate display-only item. The plugin (item/equip/OffhandShieldDisplay) shows
#                 it in the off-hand of sword_shield wielders with per-viewer equipment packets (never a real item;
#                 a real off-hand item wins). Its display block straps it to the forearm of the OTHER arm.
# Off-hand shield, third person (outward frame of the holding arm: +x outward, +y forward, +z up the arm toward the
# shoulder; FIST (0, -2, 1.5), arm box x -2..2, y -4..0): the plate face (model +X) turns ``face`` degrees from the
# outer side toward the front - people in front see the face, people behind the strapped back, people at the side
# the face at an angle - and its top (model +Y) runs up the forearm. The back of the shield (straps) rests against
# the outer-front edge of the forearm (x 2, y 0), the plate centred on that edge, ``z`` px up the arm. A display
# transform has no 45-degree limit, so the plate keeps its authored boxes.
# The left hand applies its entry as S R S (S = x mirror) in an arm space whose +x points into the body: in the
# outward frame the model appears mirrored, so the left entry maps model -X (the mirrored face) onto the face
# direction - the shield faces outward on either arm with its texture the right way round.
OFFHAND_SHIELD = {"face": 45.0, "z": 4.0, "scale": 0.72, "gap": 0.15,
                  # first person (outward frame of the screen side: +x toward the screen edge, +y up, +z toward the
                  # camera): face turned ``turn`` deg toward the screen centre, top leaning ``lean`` deg inward,
                  # centre ``at`` px from the hand origin (lower left corner like a vanilla shield)
                  "fp_turn": 28.0, "fp_lean": 8.0, "fp_at": (1.0, 3.25, -1.0), "fp_scale": 0.4,
                  "gui_scale": 0.82, "fixed_scale": 1.0, "ground_scale": 0.5}
ARM_EDGE = (2.0, 0.0)                               # outer-front edge of the holding forearm (x, y), outward frame


def _is_shield(e):
    nm = e.get("name", "")
    return e["from"][0] >= 9.0 or "strap" in nm or "buckle" in nm


def _axis_m(axis, deg):
    return _axis_rot({"x": (1.0, 0.0, 0.0), "y": (0.0, 1.0, 0.0), "z": (0.0, 0.0, 1.0)}[axis], deg)


def _apply(M, v):
    return [sum(M[i][j] * v[j] for j in range(3)) for i in range(3)]


def _corners(e):
    f, t_ = e["from"], e["to"]
    pts = [[(f, t_)[i >> k & 1][k] for k in range(3)] for i in range(8)]
    r = e.get("rotation")
    if r:
        M = _axis_m(r["axis"], r["angle"])
        o = r["origin"]
        pts = [[a + b for a, b in zip(_apply(M, [p[i] - o[i] for i in range(3)]), o)] for p in pts]
    return pts


def _unit(v):
    n = math.sqrt(sum(x * x for x in v))
    return [x / n for x in v]


def _cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def _frame(face, up, mirror):
    """Rotation (euler xyz) taking the shield face (model +X, or -X when the hand mirrors the model) to ``face`` and
    its top (model +Y) to ``up`` (made orthogonal to ``face``)."""
    f = _unit(face)
    d = sum(a * b for a, b in zip(up, f))
    u = _unit([up[i] - d * f[i] for i in range(3)])
    ex = [mirror * v for v in f]
    ez = _cross(ex, u)
    R = [[ex[i], u[i], ez[i]] for i in range(3)]
    return _euler_xyz(R)


def blade_only(model_json):
    """The sword of a sword-and-shield model without the shield (main-hand hand contexts)."""
    m = copy.deepcopy(model_json)
    m["elements"] = [e for e in m["elements"] if not _is_shield(e)]
    return m


def offhand_shield(model_json):
    """The shield of a sword-and-shield model alone, with the off-hand display block (see OFFHAND_SHIELD)."""
    m = copy.deepcopy(model_json)
    m["elements"] = [e for e in m["elements"] if _is_shield(e)]
    pts = [p for e in m["elements"] for p in _corners(e)]
    lo = [min(p[i] for p in pts) for i in range(3)]
    hi = [max(p[i] for p in pts) for i in range(3)]
    c = [(lo[i] + hi[i]) / 2 for i in range(3)]
    O = OFFHAND_SHIELD
    disp = {}
    a = math.radians(O["face"])
    n = (math.cos(a), math.sin(a), 0.0)
    t = (math.sin(a), -math.cos(a), 0.0)            # in the plate, horizontal: outward-back / inward-forward
    s = O["scale"]
    for ctx, mirror in (("thirdperson_righthand", 1.0), ("thirdperson_lefthand", -1.0)):
        rot = _frame(n, (0.0, 0.0, 1.0), mirror)
        R = _mat(*rot)

        def arm(p, R=R, mirror=mirror):
            return _apply(R, [s * mirror * (p[0] - 8.0), s * (p[1] - 8.0), s * (p[2] - 8.0)])
        q = [arm(p) for p in pts]
        qc = arm(c)
        # back of the shield on the forearm edge, plate centred on it along t, centre z px up the arm
        back = min(sum(n[k] * (p[k] - (ARM_EDGE[0], ARM_EDGE[1], 0.0)[k]) for k in range(3)) for p in q)
        along = sum(t[k] * (qc[k] - (ARM_EDGE[0], ARM_EDGE[1], 0.0)[k]) for k in range(3))
        T = [O["gap"] * n[k] - back * n[k] - along * t[k] for k in range(3)]
        T[2] = O["z"] - qc[2]
        disp[ctx] = pose(rot, [round(v, 3) for v in T], s)
    fs = O["fp_scale"]
    b, l_ = math.radians(O["fp_turn"]), math.radians(O["fp_lean"])
    fp_face = (-math.sin(b), 0.0, math.cos(b))
    fp_up = (-math.sin(l_), math.cos(l_), 0.0)
    for ctx, mirror in (("firstperson_righthand", 1.0), ("firstperson_lefthand", -1.0)):
        rot = _frame(fp_face, fp_up, mirror)
        R = _mat(*rot)
        w = _apply(R, [fs * mirror * (c[0] - 8.0), fs * (c[1] - 8.0), fs * (c[2] - 8.0)])
        disp[ctx] = pose(rot, [round(O["fp_at"][k] - w[k], 3) for k in range(3)], fs)
    # gui / frame: the face toward the viewer, turned a little for depth; ground: lying on its back
    for ctx, face, up, sc in (("gui", (-0.34, 0.0, 0.94), (0.0, 1.0, 0.0), O["gui_scale"]),
                              ("fixed", (0.0, 0.0, 1.0), (0.0, 1.0, 0.0), O["fixed_scale"]),
                              ("ground", (0.0, 1.0, 0.0), (0.0, 0.0, -1.0), O["ground_scale"])):
        rot = _frame(face, up, 1.0)
        R = _mat(*rot)
        w = _apply(R, [sc * (c[i] - 8.0) for i in range(3)])
        tr = [round(-w[k], 3) for k in range(3)]
        if ctx == "ground":
            tr[1] = round(tr[1] + 2.0, 3)
        disp[ctx] = pose(rot, tr, sc)
    disp["head"] = pose((0, 90, 0), (0, 4, 0), 0.8)
    m["display"] = disp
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
# First person blades (user decision, supersedes the r11 flat-face readability pose): the blade direction is the
# SAME world direction as the third-person "edge" pose - broad faces (+-X) sideways, edge forward, blade pitched
# at the third-person world angle (elev + 18 deg arm pitch) with the same outward lean. In first-person item
# space (+X right, +Y up, -Z forward) that is Rz(-lean) * Rx(world - 90) * Ry(spin): greatsword world 38
# lean 4, sword_shield world 44 lean 8, daggers world 48 lean 8 (r14 reaudit raised all three from the
# hip-level lance / forearm-hidden angles; r13 had already banned the drooping greatsword, feedback 5).
# The chain sickle and whip follow the same rule (r14: their old flat-face first person showed a thick haft
# with the chain off-screen and a stock fragment with the thong off-screen): chain sickle world 42 lean 10
# spin 40, whip world 33 lean 12 spin 25. Only scale/translation are first-person screen calibration;
# the direction matches third person.
PRESETS = {
    "greatsword": {"hands": ((0, 90, 35), (0, 3, 1), 0.55, (-51.932, 3.151, -2.465), (0, 2.25, 0), 0.27), "rest": (0.36, (0, 90, -45), 0.42, 0.6)},
    "sword_shield": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (-45.72, 5.746, -5.576), (0, 2.5, 0), 0.39), "rest": (0.45, (0, 90, -45), 0.5, 0.7)},
    "daggers": {"hands": ((0, 90, 35), (0, 3, 1), 0.6, (-41.722, 5.343, -5.962), (0, 3.2, 0), 0.5), "rest": (0.45, (0, 90, -45), 0.6, 0.8)},
    "staff": {"hands": ((0, 90, 40), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 2.25, 0), 0.34), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellstaff": {"hands": ((0, 90, 40), (0, 4, 1.5), 0.55, (0, 90, -20), (0, 2.25, 0), 0.34), "rest": (0.34, (0, 90, -45), 0.42, 0.6)},
    "bellhammer": {"hands": ((0, 90, 30), (0, 3, 1), 0.55, (0, 90, -20), (0, 2.0, 0), 0.28), "rest": (0.4, (0, 90, -45), 0.45, 0.65)},
    "tome": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 90, -15), (0, 5.2, 0), 0.3), "rest": (0.5, (0, 90, 0), 0.75, 0.9)},
    # whip third person: the plaited S lies in one plane, so the plain (0, 90, 20) pose showed it edge-on as a
    # stiff rod from the side (r5). (20, 45, 0) = the same pose spun -45 deg about the thong's own axis
    # (Ry(90) Rz(20) Ry(-45)): the curve reads from the front and from the side.
    # first person r14: same world direction as third person (world 33, lean 12, spin 25), 0.24 - the adv-critic
    # pose showed only a stock fragment with the thong off-screen
    "whip": {"hands": ((20, 45, 0), (0, 4, 1.5), 0.6, (-53.024, 34.849, -7.931), (0, 3.1, 0), 0.24),
             "rest": (0.4, (0, 90, -30), 0.38, 0.55)},
    "chain_sickle": {"hands": ((0, 90, 10), (0, 3, 1), 0.6, (-41.218, 47.044, -9.818), (0, 4.6, 0), 0.3), "rest": (0.45, (0, 90, -30), 0.45, 0.65)},
    "war_fan": {"hands": ((0, 90, 90), (0, 2, 1), 0.45, (0, 90, -10), (0, 2.9, 0), 0.24), "rest": (0.45, (0, 90, 0), 0.5, 0.7)},
    "twin_fans": {"hands": ((0, 90, 90), (0, 2, 1), 0.5, (0, 70, -10), (0, 3, 0), 0.25), "rest": (0.45, (0, 90, 0), 0.55, 0.75)},
}


def bow_display(hold, fp_s=0.38, tp_s=0.8, gui_s=0.72):
    """Bows keep the vanilla-bow layout (XY plane, grip at (4, 11.5)) and batch A's calibrated BOW_DISPLAY,
    rescaled about the grip so the hero bow (19 x 21 units, larger than a 16 px sprite) sits like the others.
    r14 reaudit: the vanilla third-person translation left the grip ~3.8 px below the fist (the bow hung under
    the hand at waist height, limbs horizontal); land the grip on FIST like every other family (the draw pose
    raises the arm, so a fist-centred grip is right there too). First person moves in from the right edge."""
    from weapons_a_3d import BOW_DISPLAY, rescaled
    d = rescaled(BOW_DISPLAY, hold, {"firstperson_righthand": fp_s, "thirdperson_righthand": tp_s})
    land = _land(d["thirdperson_righthand"]["rotation"], tp_s, hold)
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        d[ctx]["translation"] = land
    for ctx in ("firstperson_righthand", "firstperson_lefthand"):
        tr = d[ctx]["translation"]
        d[ctx]["translation"] = [round(tr[0] - 0.9, 3), round(tr[1] - 0.4, 3), tr[2]]
    for ctx, sc in (("gui", gui_s), ("fixed", gui_s), ("ground", 0.4)):
        d[ctx] = dict(d[ctx], scale=[sc, sc, sc])
    return d
