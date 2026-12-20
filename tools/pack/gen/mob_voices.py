"""RESONA mob voice designs: one function per (family, event); ``v`` is the variation index.

Every family has ambient / hurt / death. Shapes follow the world (ART.md): resonance and bells, rust and
clockwork, glass, frost, swamp, the void, the hushed cult, beasts, vermin, insects, oozes, birds.
Nothing here samples or imitates a vanilla Minecraft sound file; it is all synthesised from scratch.
"""
from __future__ import annotations

import numpy as np

from .sfx import (SR, TAU, band_noise, bubble, chirp, click_train, damped, env_ar, env_exp, ffilt, grains, hp,
                  impulses, lin, logc, lp, bp, mix, modal, n_of, noise, pad, place, resonate, reverb,
                  smooth_noise, stickslip, tone, tvfilt, vox, whisper, zeros)


def _u(rng, a, b):
    return float(rng.uniform(a, b))


# ================================================================ shared building blocks
def breath_burst(dur, fc, q, rng, attack=0.004, release=None):
    n = n_of(dur)
    return band_noise(dur, fc, q, rng) * env_ar(n, attack, release or dur * 0.8)


def sniff(rng, at=0.0, fc=3200):
    out = zeros(at + 0.12)
    place(out, breath_burst(0.07, fc, 1.5, rng), at, 0.5)
    return out


def metal_hit(rng, f0, decay=0.5, bright=1.0, ratios=(1.0, 2.32, 4.25, 6.63, 9.38, 12.4)):
    freqs = [f0 * r * _u(rng, 0.985, 1.015) for r in ratios]
    decays = [decay / (1 + 0.6 * i) for i in range(len(ratios))]
    amps = [1.0 / (1 + i * (1.4 - 0.5 * bright)) for i in range(len(ratios))]
    return modal(freqs, decays, amps, rng, beat=0.003)


def bell(rng, f0, decay=2.5, cracked=0.0):
    # hum, prime, minor third, fifth, nominal, upper partials (a church-bell spectrum)
    ratios = (0.5, 1.0, 1.183, 1.506, 2.0, 2.514, 2.662, 3.011, 4.166, 5.433, 6.796, 8.215, 9.98)
    amps = (0.5, 1.0, 0.7, 0.35, 0.65, 0.3, 0.25, 0.2, 0.15, 0.1, 0.07, 0.05, 0.035)
    freqs = [f0 * r * (1 + cracked * _u(rng, -0.02, 0.02)) for r in ratios]
    decays = [decay * k for k in (1.3, 1.0, 0.8, 0.55, 0.5, 0.35, 0.3, 0.25, 0.18, 0.12, 0.09, 0.07, 0.05)]
    y = modal(freqs, decays, amps, rng, attack=0.002, beat=0.0015 + cracked * 0.01, tail=3.5)
    strike = resonate(impulses(0.004, [0]), [f0 * 7.3, f0 * 11.1, 2600], [0.02, 0.012, 0.008], [1, 0.6, 0.4])
    y[:len(strike)] += 0.25 * strike[:len(y)] / max(np.abs(strike).max(), 1e-9) * np.abs(y).max()
    if cracked:
        n = len(y)
        y = y * (1 + cracked * 0.6 * smooth_noise(n, 35, rng))
    return y


def glass_ring(rng, f0, decay=1.4):
    ratios = (1.0, 2.32, 3.66, 5.12, 6.9)
    freqs = [f0 * r * _u(rng, 0.99, 1.01) for r in ratios]
    return modal(freqs, [decay / (1 + i) for i in range(5)], [1, 0.45, 0.25, 0.15, 0.08], rng, beat=0.002)


def tink(rng, lo=2600, hi=6500, decay=(0.05, 0.18)):
    f = _u(rng, lo, hi)
    d = float(rng.uniform(*decay))
    return modal([f, f * 2.7, f * 4.1], [d, d * 0.5, d * 0.3], [1, 0.35, 0.15], rng, attack=0.0005)


def tinkles(rng, dur, count, lo=2600, hi=6500, decay=(0.05, 0.18), amp_pts=((0, 1), (1, 1))):
    out = zeros(dur + 0.6)
    for _ in range(count):
        tm = float(rng.uniform(0, dur) ** 1.0)
        a = float(np.interp(tm / dur, [p[0] for p in amp_pts], [p[1] for p in amp_pts]))
        place(out, tink(rng, lo, hi, decay), tm, a * _u(rng, 0.3, 1.0))
    return out


def wind(dur, rng, fc_pts, q=2.5, amp_pts=((0, 0), (0.3, 1), (1, 0))):
    n = n_of(dur)
    tt = np.linspace(0, dur, 64)
    fcs = logc(64, fc_pts)

    def g(tc, f):
        fc = np.interp(tc[:, 0], tt, fcs)[:, None]
        return bp(f, fc, q) + 0.5 * bp(f, fc * 2.1, q * 1.5)

    return tvfilt(noise(n, rng), g) * lin(n, amp_pts)


def wood_creak(dur, rng, rate_pts=((0, 45), (1, 70)), body=1.0):
    ex = stickslip(dur, rate_pts, rng)
    return resonate(ex, [180 * body, 410 * body, 730 * body, 1250 * body], [0.03, 0.022, 0.015, 0.01], [1, 0.6, 0.35, 0.2])


def metal_creak(dur, rng, rate_pts=((0, 35), (1, 55)), body=1.0):
    ex = stickslip(dur, rate_pts, rng, jitter=0.15)
    return resonate(ex, [230 * body, 545 * body, 1210 * body, 2280 * body], [0.08, 0.06, 0.04, 0.02], [1, 0.8, 0.5, 0.3])


def thud(rng, f=70, decay=0.18):
    y = modal([f, f * 1.6, f * 2.9], [decay, decay * 0.6, decay * 0.3], [1, 0.5, 0.2], rng, attack=0.002)
    place(y, breath_burst(0.08, 300, 0.7, rng), 0.0, 0.6)
    return y


def splat(rng, dur=0.18, fc0=1400, fc1=300):
    n = n_of(dur)
    tt = np.linspace(0, dur, 32)
    fcs = logc(32, [(0, fc0), (1, fc1)])
    y = tvfilt(noise(n, rng), lambda tc, f: bp(f, np.interp(tc[:, 0], tt, fcs)[:, None], 1.4) * lp(f, 2500, 2))
    return y * env_exp(n, 0.002, dur * 0.3)


# ================================================================ humans & cult
def brigand(event, v, rng):
    b = _u(rng, 0.93, 1.0)
    if event == "ambient":
        if v == 0:   # "hmph"
            y = vox(0.38, [(0, 118), (1, 98)], [(0, "m"), (1, "m")], rng, body=b, rough=0.12, breath=0.25, release=0.12)
            return mix(breath_burst(0.08, 1200, 1.0, rng) * 0.25, np.concatenate([zeros(0.03), y]))
        if v == 1:   # "heh heh"
            out = zeros(0.6)
            for i, tm in enumerate((0.0, 0.2)):
                place(out, breath_burst(0.05, 1500, 1.2, rng), tm, 0.35)
                place(out, vox(0.13, [(0, 150 - 10 * i), (1, 128 - 10 * i)], [(0, "e"), (1, "uh")], rng, body=b,
                               rough=0.1, breath=0.25, attack=0.01, release=0.05), tm + 0.03)
            return out
        if v == 2:   # grumble "uh-hm"
            return vox(0.7, [(0, 112), (0.5, 104), (1, 92)], [(0, "uh"), (0.55, "o"), (0.7, "m"), (1, "m")], rng,
                       body=b, rough=0.18, sub=0.08, breath=0.2, amp_pts=[(0, 0.8), (0.5, 1), (1, 0.6)])
        # clicked tongue + "hah"
        out = zeros(0.55)
        place(out, breath_burst(0.06, 1300, 1.0, rng), 0.0, 0.4)
        place(out, vox(0.3, [(0, 135), (1, 105)], [(0, "a"), (1, "uh")], rng, body=b, rough=0.1, breath=0.35), 0.04)
        return out
    if event == "hurt":
        f = _u(rng, 175, 205) + 12 * v
        out = zeros(0.4)
        place(out, breath_burst(0.04, 1800, 1.0, rng), 0, 0.5)
        place(out, vox(0.28 + 0.04 * v, [(0, f), (0.25, f * 0.92), (1, f * 0.72)], [(0, "uh"), (0.4, "a"), (1, "uh")],
                       rng, body=b, rough=0.28, sub=0.1, breath=0.3, attack=0.006, release=0.1), 0.015)
        return out
    f = _u(rng, 165, 185)
    return vox(1.05 + 0.15 * v, [(0, f), (0.2, f * 0.95), (1, f * 0.45)], [(0, "a"), (0.5, "o"), (1, "u")], rng,
               body=b, rough=0.3, sub=0.2, jitter=0.03, breath=0.35, amp_pts=[(0, 1), (0.6, 0.65), (1, 0.15)],
               attack=0.01, release=0.35)


def ghoul(event, v, rng, wet=False):
    b = _u(rng, 0.86, 0.94)
    if event == "ambient":
        if v == 0:   # long moan
            y = vox(1.25, [(0, 84), (0.5, 76), (1, 80)], [(0, "o"), (0.6, "u"), (1, "u")], rng, body=b, rough=0.35,
                    sub=0.25, jitter=0.04, breath=0.55, amp_pts=[(0, 0.4), (0.4, 1), (1, 0.3)], attack=0.15, release=0.4)
        elif v == 1:  # rasping inhale + short fry
            y = whisper(0.6, [(0, "a"), (1, "i")], rng, body=b, amp_pts=[(0, 0.2), (0.8, 1), (1, 0.6)]) * 0.8
            y = mix(y, np.concatenate([zeros(0.55), vox(0.5, [(0, 46), (1, 38)], [(0, "uh"), (1, "o")], rng, body=b,
                                                         rough=0.4, jitter=0.12, breath=0.4, tilt=0.8)]))
        else:        # muttered groan pair
            y = zeros(1.1)
            place(y, vox(0.42, [(0, 95), (1, 82)], [(0, "uh"), (1, "o")], rng, body=b, rough=0.4, sub=0.3, breath=0.5), 0)
            place(y, vox(0.5, [(0, 88), (1, 72)], [(0, "o"), (1, "u")], rng, body=b, rough=0.4, sub=0.3, breath=0.5), 0.5)
        if wet:
            y = mix(y, gurgle(rng, len(y) / SR, 0.35))
        return y
    if event == "hurt":
        f = _u(rng, 115, 135) + 8 * v
        y = vox(0.32, [(0, f), (1, f * 0.7)], [(0, "a"), (1, "uh")], rng, body=b, rough=0.55, sub=0.35, jitter=0.05,
                breath=0.55, attack=0.005, release=0.12)
        y = mix(y, breath_burst(0.22, 2600, 1.2, rng) * 0.25)
        if wet:
            y = mix(y, gurgle(rng, 0.3, 0.5))
        return y
    y = vox(1.4 + 0.2 * v, [(0, 70), (0.3, 52), (1, 32)], [(0, "o"), (0.5, "uh"), (1, "u")], rng, body=b, rough=0.5,
            sub=0.4, jitter=0.15, breath=0.6, tilt=0.8, amp_pts=[(0, 1), (0.7, 0.6), (1, 0.1)], attack=0.02, release=0.5)
    y = mix(y, np.concatenate([zeros(1.0), whisper(0.7, [(0, "uh"), (1, "u")], rng, body=b,
                                                    amp_pts=[(0, 0.5), (1, 0)]) * 0.5]))
    if wet:
        y = mix(y, gurgle(rng, 1.5, 0.6))
    return y


def gurgle(rng, dur, level):
    out = zeros(dur + 0.1)
    tm = 0.0
    while tm < dur:
        place(out, bubble(_u(rng, 160, 480), _u(rng, 0.03, 0.07), rng, rise=_u(rng, 0.3, 0.8)), tm, _u(rng, 0.3, 1.0) * level)
        tm += rng.exponential(0.045)
    return ffilt(out, lambda f: lp(f, 1800, 2))


def crone(event, v, rng):
    if event == "ambient":
        if v == 1:   # muttering hum
            return vox(1.0, [(0, 215), (0.4, 235), (1, 200)], [(0, "m"), (0.3, "u"), (0.6, "m"), (1, "o")], rng,
                       body=1.18, rough=0.2, vib=(5.5, 0.02), breath=0.3, amp_pts=[(0, 0.6), (0.5, 1), (1, 0.5)])
        out = zeros(0.9)
        syl = 5 if v == 0 else 4
        for i in range(syl):
            tm = i * 0.13
            f = 430 - i * (32 if v == 0 else 40)
            place(out, breath_burst(0.04, 2200, 1.2, rng), tm, 0.3)
            place(out, vox(0.1, [(0, f), (1, f * 0.9)], [(0, "e"), (1, "a")], rng, body=1.2, rough=0.3, breath=0.35,
                           attack=0.005, release=0.04), tm + 0.02, 1 - i * 0.12)
        return out
    if event == "hurt":
        f = _u(rng, 480, 540) + 20 * v
        return vox(0.32, [(0, f), (0.3, f * 1.05), (1, f * 0.8)], [(0, "a"), (1, "e")], rng, body=1.2, rough=0.35,
                   breath=0.3, attack=0.006, release=0.1)
    return vox(1.3 + 0.2 * v, [(0, 460), (0.25, 430), (1, 170)], [(0, "a"), (0.5, "o"), (1, "u")], rng, body=1.2,
               rough=0.3, vib=(6.0, 0.03), jitter=0.03, breath=0.35, amp_pts=[(0, 1), (0.6, 0.6), (1, 0.1)], release=0.4)


def sorceress(event, v, rng):
    if event == "ambient":
        if v == 0:   # soft "hm-hm" laugh with a glass glint
            out = zeros(0.9)
            for i, tm in enumerate((0.0, 0.2)):
                place(out, vox(0.17, [(0, 290 - 20 * i), (1, 255 - 20 * i)], [(0, "m"), (1, "m")], rng, body=1.16,
                               breath=0.25, release=0.06), tm)
            place(out, glass_ring(rng, _u(rng, 1700, 2100), 0.9), 0.32, 0.25)
            return out
        y = vox(1.2, [(0, 250), (0.5, 262), (1, 236)], [(0, "u"), (0.5, "o"), (1, "u")], rng, body=1.15, vib=(5.0, 0.02),
                breath=0.15, amp_pts=[(0, 0.3), (0.4, 1), (1, 0.4)], attack=0.2, release=0.4)
        return mix(reverb(y, rng, rt=1.5, wet=0.3), tinkles(rng, 1.0, 5, 3000, 6000, (0.2, 0.5)) * 0.15)
    if event == "hurt":
        y = vox(0.25, [(0, 340 + 20 * v), (1, 290)], [(0, "a"), (1, "uh")], rng, body=1.16, rough=0.1, breath=0.45,
                attack=0.005, release=0.08)
        return mix(y, tinkles(rng, 0.15, 6, 2800, 6000, (0.05, 0.2)) * 0.35)
    y = vox(1.6, [(0, 330), (0.3, 300), (1, 150)], [(0, "a"), (0.6, "o"), (1, "u")], rng, body=1.15, vib=(5.5, 0.025),
            breath=0.25, amp_pts=[(0, 1), (0.7, 0.6), (1, 0)], release=0.5)
    y = reverb(y, rng, rt=1.8, wet=0.35)
    sh = tinkles(rng, 0.5, 35, 2500, 6500, (0.04, 0.25), amp_pts=((0, 1), (1, 0.2))) * 0.4
    return mix(y, np.concatenate([zeros(0.9 + 0.1 * v), sh]))


def priest(event, v, rng):
    b = 0.92
    if event == "ambient":
        if v == 0:   # three chanted syllables
            out = zeros(1.6)
            for i, (tm, f, vw) in enumerate(((0.0, 110, "o"), (0.42, 110, "a"), (0.84, 104, "u"))):
                place(out, vox(0.5, [(0, f), (1, f)], [(0, "m"), (0.2, vw), (1, vw)], rng, body=b, breath=0.12,
                               vib=(4.5, 0.008), attack=0.06, release=0.15), tm)
            return reverb(out, rng, rt=2.2, wet=0.35)
        if v == 1:   # low hum
            y = vox(1.3, [(0, 98), (1, 96)], [(0, "m"), (0.5, "u"), (1, "m")], rng, body=b, breath=0.1,
                    amp_pts=[(0, 0.2), (0.4, 1), (1, 0.3)], attack=0.2, release=0.4)
            return reverb(y, rng, rt=2.2, wet=0.35)
        y = whisper(1.0, [(0, "o"), (0.3, "a"), (0.55, "e"), (0.8, "u"), (1, "m")], rng, body=b,
                    amp_pts=[(0, 0.3), (0.3, 1), (0.6, 0.5), (0.8, 1), (1, 0.2)])
        return reverb(y, rng, rt=2.0, wet=0.4)
    if event == "hurt":
        y = vox(0.27, [(0, 150 + 10 * v), (1, 112)], [(0, "uh"), (1, "o")], rng, body=b, rough=0.2, breath=0.3,
                attack=0.006, release=0.1)
        return reverb(y, rng, rt=1.2, wet=0.2)
    y = vox(1.6, [(0, 140), (0.25, 132), (1, 70)], [(0, "a"), (0.5, "o"), (1, "u")], rng, body=b, vib=(4.5, 0.015),
            rough=0.15, breath=0.25, amp_pts=[(0, 1), (0.7, 0.5), (1, 0)], release=0.5)
    return reverb(y, rng, rt=2.6, wet=0.4)


def choir(event, v, rng):
    roots = (220.0, 207.7, 233.1)
    r = roots[v % 3]
    if event == "ambient":
        chords = ((1, 1.189, 1.414), (1, 1.2, 1.5), (1, 1.06, 1.498))[v % 3]   # minor / tritone colours
        out = zeros(1.8)
        for i, c in enumerate(chords):
            y = vox(1.6, [(0, r * c), (1, r * c * 0.995)], [(0, "u"), (0.4, "a"), (1, "o")], rng, body=1.1,
                    vib=(5.0 + 0.4 * i, 0.012), breath=0.12, amp_pts=[(0, 0.0), (0.35, 1), (1, 0.4)],
                    attack=0.25, release=0.5)
            place(out, y, 0.04 * i, 0.6)
        return mix(reverb(out, rng, rt=2.8, wet=0.45), tinkles(rng, 1.4, 4, 4000, 7500, (0.3, 0.6)) * 0.06)
    if event == "hurt":
        out = zeros(0.5)
        place(out, breath_burst(0.06, 2400, 1.0, rng), 0, 0.5)
        for c in (1, 1.06, 1.414):
            place(out, vox(0.32, [(0, r * c * 1.3), (1, r * c * 1.1)], [(0, "a"), (1, "e")], rng, body=1.1, rough=0.12,
                           breath=0.2, attack=0.008, release=0.12), 0.03, 0.5)
        return reverb(out, rng, rt=1.6, wet=0.3)
    out = zeros(2.0)
    for i, c in enumerate((1, 1.189, 1.498)):
        place(out, vox(1.8, [(0, r * c * 1.2), (0.3, r * c * 1.1), (1, r * c * 0.55)], [(0, "a"), (0.5, "o"), (1, "u")],
                       rng, body=1.1, vib=(5.2, 0.02), breath=0.18, amp_pts=[(0, 1), (0.6, 0.6), (1, 0)], release=0.6),
              0.03 * i, 0.55)
    return reverb(out, rng, rt=3.0, wet=0.5)


def whisperer(event, v, rng):
    if event == "ambient":
        seqs = ([(0, "e"), (0.3, "a"), (0.55, "o"), (1, "u")], [(0, "i"), (0.4, "u"), (0.7, "e"), (1, "a")],
                [(0, "o"), (0.5, "e"), (1, "m")])
        amp = [(0, 0.2), (0.15, 1), (0.3, 0.3), (0.45, 1), (0.6, 0.4), (0.8, 0.9), (1, 0)]
        y = whisper(1.1, seqs[v % 3], rng, body=1.05, amp_pts=amp)
        ghost = chirp(1.1, [(0, 620), (1, 560)], harm=(1.0, 0.2), vib=(4, 0.01), rng=rng, attack=0.3, release=0.5) * 0.12
        return reverb(mix(y, ghost), rng, rt=2.4, wet=0.5)
    if event == "hurt":
        y = mix(breath_burst(0.2, 3500, 1.2, rng), whisper(0.3, [(0, "a"), (1, "uh")], rng, body=1.05) * 0.8)
        return reverb(y, rng, rt=1.6, wet=0.4)
    y = whisper(1.6, [(0, "a"), (0.4, "o"), (1, "u")], rng, body=1.05, amp_pts=[(0, 1), (0.5, 0.6), (1, 0)])
    ghost = chirp(1.6, [(0, 700), (1, 300)], harm=(1.0, 0.25), rng=rng, attack=0.05, release=0.8) * 0.15
    return reverb(mix(y, ghost), rng, rt=3.0, wet=0.6)


# ================================================================ beasts
def hound(event, v, rng, jackal=False):
    b = 1.35 if not jackal else 1.5
    if event == "ambient":
        if v == 0:   # growl
            return vox(0.85, [(0, 100), (0.5, 108), (1, 96)], [(0, "o"), (1, "u")], rng, body=b, rough=0.6, sub=0.5,
                       jitter=0.05, breath=0.35, rough_rate=60, amp_pts=[(0, 0.5), (0.3, 1), (1, 0.6)], attack=0.08)
        if v == 1:   # two barks
            out = zeros(0.55)
            for i, tm in enumerate((0.0, 0.24)):
                f = (430 if not jackal else 620) - 30 * i
                place(out, vox(0.14, [(0, f), (0.3, f * 1.08), (1, f * 0.75)], [(0, "a"), (1, "uh")], rng, body=b,
                               rough=0.3, sub=0.15, breath=0.35, attack=0.004, release=0.06), tm)
            return out
        out = zeros(0.7)       # sniffing + huff
        for i in range(3):
            place(out, sniff(rng, 0, 3500), i * 0.12)
        place(out, breath_burst(0.2, 900, 0.8, rng), 0.42, 0.6)
        return out
    if event == "hurt":
        f = (950 if not jackal else 1250) + 60 * v
        return vox(0.2, [(0, f), (0.2, f * 1.15), (1, f * 0.7)], [(0, "i"), (1, "a")], rng, body=b + 0.1, rough=0.2,
                   breath=0.3, attack=0.004, release=0.07)
    out = zeros(1.3)
    for i in range(3):
        f = (820 if not jackal else 1050) - 120 * i
        place(out, vox(0.24, [(0, f), (1, f * 0.8)], [(0, "i"), (1, "u")], rng, body=b + 0.1, rough=0.15, breath=0.35,
                       amp_pts=[(0, 1), (1, 0.5)]), i * 0.3, 1 - 0.25 * i)
    place(out, breath_burst(0.35, 800, 0.8, rng), 0.9, 0.35)
    return out


def frostwolf(event, v, rng):
    if event == "ambient":
        if v == 2:
            return mix(hound("ambient", 0, rng) * 0.9, tinkles(rng, 0.8, 4, 4500, 8000, (0.15, 0.4)) * 0.08)
        f = _u(rng, 410, 450)
        y = vox(1.7, [(0, f), (0.2, f * 1.45), (0.65, f * 1.35), (1, f * 0.85)], [(0, "u"), (0.3, "o"), (0.8, "o"), (1, "u")],
                rng, body=1.3, vib=(5.5, 0.012), breath=0.2, rough=0.05, amp_pts=[(0, 0.2), (0.25, 1), (0.8, 0.8), (1, 0)],
                attack=0.12, release=0.5)
        y = mix(y, wind(1.8, rng, [(0, 900), (1, 1400)], q=3, amp_pts=((0, 0), (0.5, 0.08), (1, 0))))
        return reverb(mix(y, tinkles(rng, 1.5, 5, 4500, 8000, (0.2, 0.5)) * 0.08), rng, rt=2.5, wet=0.35)
    if event == "hurt":
        return mix(hound("hurt", v, rng), tinkles(rng, 0.2, 5, 3500, 7000, (0.05, 0.2)) * 0.18)
    f = 640
    y = vox(1.5, [(0, f), (0.3, f * 0.95), (1, f * 0.45)], [(0, "o"), (0.6, "u"), (1, "u")], rng, body=1.3,
            vib=(6, 0.02), breath=0.3, amp_pts=[(0, 1), (0.7, 0.5), (1, 0)], release=0.5)
    return reverb(mix(y, tinkles(rng, 1.0, 10, 3500, 8000, (0.1, 0.4), ((0, 1), (1, 0))) * 0.12), rng, rt=2.5, wet=0.3)


def bear(event, v, rng, big=False):
    b = 0.62 if not big else 0.5
    lo = 1.0 if not big else 0.72
    if event == "ambient":
        if v == 1 and not big:   # huff-snort
            out = zeros(0.8)
            place(out, breath_burst(0.18, 600, 0.9, rng), 0.0, 0.8)
            place(out, breath_burst(0.25, 900, 0.9, rng), 0.3, 0.7)
            return out
        y = vox(1.2 if not big else 1.9, [(0, 70 * lo), (0.5, 78 * lo), (1, 62 * lo)], [(0, "o"), (0.5, "a"), (1, "o")],
                rng, body=b, rough=0.5, sub=0.55, jitter=0.05, breath=0.2, rough_rate=50,
                amp_pts=[(0, 0.3), (0.35, 1), (1, 0.5)], attack=0.12, release=0.35)
        if big:
            y2 = vox(1.9, [(0, 105), (0.5, 118), (1, 92)], [(0, "a"), (1, "o")], rng, body=0.7, rough=0.6, sub=0.4, breath=0.3,
                     amp_pts=[(0, 0.2), (0.4, 1), (1, 0.3)], attack=0.2, release=0.4) * 0.5
            rumble = tone(np.full(n_of(1.9), 38.0)) * lin(n_of(1.9), [(0, 0), (0.4, 0.5), (1, 0)])
            y = reverb(mix(y, y2, rumble), rng, rt=2.0, wet=0.3, damp=1800)
        return y
    if event == "hurt":
        f = (110 if not big else 80) + 8 * v
        y = vox(0.5 if not big else 0.8, [(0, f), (0.3, f * 1.05), (1, f * 0.7)], [(0, "a"), (1, "o")], rng, body=b,
                rough=0.5, sub=0.4, breath=0.2, attack=0.01, release=0.15)
        return reverb(y, rng, rt=1.5, wet=0.25, damp=2000) if big else y
    y = vox(1.5 if not big else 2.4, [(0, 85 * lo), (0.3, 75 * lo), (1, 42 * lo)], [(0, "a"), (0.5, "o"), (1, "u")], rng,
            body=b, rough=0.5, sub=0.5, jitter=0.08, breath=0.25, amp_pts=[(0, 1), (0.7, 0.6), (1, 0)], release=0.6)
    if big:
        y = mix(y, np.concatenate([zeros(1.6), thud(rng, 48, 0.4) * 0.8]))
        y = reverb(y, rng, rt=2.6, wet=0.35, damp=1800)
    return y


def boar(event, v, rng):
    if event == "ambient":
        out = zeros(0.75)
        if v == 1:   # snort
            place(out, ffilt(noise(n_of(0.16), rng), lambda f: bp(f, 900, 2.5) + 0.6 * bp(f, 2100, 3)) * env_exp(n_of(0.16), 0.003, 0.05), 0)
            place(out, ffilt(noise(n_of(0.16), rng), lambda f: bp(f, 850, 2.5) + 0.6 * bp(f, 2000, 3)) * env_exp(n_of(0.16), 0.003, 0.05), 0.22, 0.7)
            return out
        for i in range(3 if v == 0 else 2):
            f = _u(rng, 95, 120)
            place(out, vox(0.16, [(0, f), (1, f * 0.85)], [(0, "o"), (1, "u")], rng, body=0.9, rough=0.5, sub=0.3,
                           breath=0.45, attack=0.008, release=0.05), i * 0.22)
        return out
    if event == "hurt":
        f = _u(rng, 700, 780) + 40 * v
        return vox(0.36, [(0, f), (0.3, f * 1.2), (1, f * 0.85)], [(0, "i"), (1, "e")], rng, body=1.1, rough=0.45,
                   sub=0.15, breath=0.3, attack=0.006, release=0.1)
    y = vox(1.0 + 0.1 * v, [(0, 880), (0.4, 700), (1, 280)], [(0, "i"), (0.5, "e"), (1, "o")], rng, body=1.05, rough=0.5,
            sub=0.25, breath=0.35, amp_pts=[(0, 1), (0.7, 0.6), (1, 0.1)], release=0.3)
    return mix(y, np.concatenate([zeros(0.95), vox(0.25, [(0, 100), (1, 80)], [(0, "o"), (1, "u")], rng, body=0.9,
                                                    rough=0.5, breath=0.5) * 0.6]))


def ram(event, v, rng):
    if event == "ambient":
        f = _u(rng, 330, 420)
        return vox(0.75, [(0, f), (0.2, f * 1.05), (1, f * 0.9)], [(0, "m"), (0.12, "e"), (0.7, "a"), (1, "e")], rng,
                   body=1.08, rough=0.2, vib=(8.0 + v, 0.05), breath=0.25,
                   amp_pts=[(0, 0.6), (0.2, 1), (0.5, 0.7), (0.7, 1), (1, 0.4)], attack=0.03, release=0.15)
    if event == "hurt":
        f = _u(rng, 500, 560)
        return vox(0.32, [(0, f), (1, f * 0.85)], [(0, "e"), (1, "a")], rng, body=1.1, rough=0.3, vib=(9, 0.05),
                   breath=0.3, attack=0.006, release=0.08)
    return vox(1.0 + 0.15 * v, [(0, 470), (0.3, 430), (1, 220)], [(0, "e"), (0.5, "a"), (1, "uh")], rng, body=1.08,
               rough=0.3, vib=(7, 0.06), breath=0.35, amp_pts=[(0, 1), (0.6, 0.6), (1, 0)], release=0.3)


def raptor(event, v, rng):
    if event == "ambient":
        out = zeros(1.0)
        for i in range(1 if v != 1 else 2):
            f = _u(rng, 1900, 2300)
            place(out, chirp(0.55, [(0, f * 0.9), (0.15, f * 1.15), (1, f * 0.7)], harm=(1, 0.45, 0.2, 0.08),
                             rough=0.35, rough_rate=120, rng=rng, attack=0.01, release=0.2), i * 0.45, 1 - 0.3 * i)
        return reverb(out, rng, rt=1.8, wet=0.3)
    if event == "hurt":
        f = _u(rng, 2400, 2700)
        out = zeros(0.4)
        for i in range(2):
            place(out, chirp(0.1, [(0, f), (1, f * 0.85)], harm=(1, 0.5, 0.2), rough=0.4, rough_rate=150, rng=rng,
                             attack=0.003, release=0.04), i * 0.12)
        return mix(out, wing_flutter(rng, 0.3) * 0.4)
    y = chirp(0.9, [(0, 2500), (0.2, 2200), (1, 900)], harm=(1, 0.45, 0.2), rough=0.4, rough_rate=110, rng=rng,
              release=0.4)
    return mix(y, wing_flutter(rng, 0.9) * 0.45)


def wing_flutter(rng, dur, rate=18):
    n = n_of(dur)
    t = np.arange(n) / SR
    am = np.clip(np.sin(TAU * rate * t), 0, None) ** 2
    return ffilt(noise(n, rng), lambda f: bp(f, 700, 0.8)) * am * lin(n, [(0, 1), (1, 0)])


def crow(event, v, rng):
    def caw(f, dur=0.22):
        return vox(dur, [(0, f), (0.3, f * 1.05), (1, f * 0.85)], [(0, "a"), (1, "uh")], rng, body=1.45, rough=0.7,
                   sub=0.45, breath=0.45, rough_rate=90, attack=0.006, release=0.06)

    if event == "ambient":
        out = zeros(1.0)
        for i in range((2, 3, 1)[v % 3]):
            place(out, caw(_u(rng, 540, 640)), i * 0.3, 1 - 0.15 * i)
        return reverb(out, rng, rt=1.4, wet=0.25)
    if event == "hurt":
        return mix(caw(_u(rng, 700, 780), 0.16), wing_flutter(rng, 0.35, 22) * 0.4)
    return mix(vox(0.55, [(0, 700), (1, 380)], [(0, "a"), (1, "u")], rng, body=1.45, rough=0.7, sub=0.4, breath=0.5,
                   amp_pts=[(0, 1), (1, 0.2)], release=0.2), wing_flutter(rng, 0.8, 20) * 0.4)


def vermin(event, v, rng):
    def squeak(dur, f, shape):
        return chirp(dur, [(0, f), (0.4, f * shape), (1, f * 0.85)], harm=(1, 0.25, 0.06), rough=0.15, rough_rate=80,
                     rng=rng, attack=0.004, release=0.02)

    if event == "ambient":
        out = zeros(0.7)
        tm = 0.0
        for i in range((3, 2, 4)[v % 3]):
            place(out, squeak(_u(rng, 0.05, 0.1), _u(rng, 2600, 3600), _u(rng, 1.1, 1.3)), tm, _u(rng, 0.6, 1.0))
            tm += _u(rng, 0.09, 0.16)
        place(out, sniff(rng, 0, 4000), tm + 0.05, 0.6)
        return out
    if event == "hurt":
        return squeak(0.18, _u(rng, 3400, 3900), 1.3) * 1.0
    out = zeros(0.8)
    place(out, chirp(0.45, [(0, 4000), (0.3, 3500), (1, 1800)], harm=(1, 0.25, 0.06), rough=0.25, rough_rate=60, rng=rng,
                     attack=0.004, release=0.15), 0)
    place(out, squeak(0.06, 2400, 1.05), 0.55, 0.35)
    return out


def toad(event, v, rng):
    def croak(dur, rate_pts, f1, f2, amp=1.0):
        times = click_train(dur, rate_pts, rng, jitter=0.05, amp_jitter=0.2)
        ex = impulses(dur, times, [_u(rng, 0.7, 1.0) for _ in times])
        y = resonate(ex, [f1, f2, f2 * 2.2], [0.012, 0.007, 0.004], [1, 0.6, 0.2])
        n = len(y)
        return y * lin(n, [(0, 0), (0.15, 1), (0.7, 0.8), (1, 0)]) * amp

    if event == "ambient":
        out = zeros(1.0)
        place(out, croak(0.38, [(0, 32), (1, 26)], _u(rng, 330, 380), _u(rng, 850, 950)), 0)
        if v != 1:
            place(out, croak(0.3, [(0, 30), (1, 24)], 320, 880, 0.8), 0.5)
        else:
            place(out, gurgle(rng, 0.25, 0.4), 0.45)
        return out
    if event == "hurt":
        return croak(0.2, [(0, 55), (1, 45)], _u(rng, 450, 520), 1200)
    return mix(croak(1.0 + 0.1 * v, [(0, 30), (1, 9)], 330, 820), np.concatenate([zeros(0.6), gurgle(rng, 0.6, 0.5)]))


# ================================================================ spirits & elementals
def wisp(event, v, rng):
    def note(f, dur, a=1.0):
        n = n_of(dur)
        y = tone(np.full(n, f) * (1 + 0.006 * np.sin(TAU * 5 * np.arange(n) / SR)), (1, 0.22, 0.07), rng)
        br = ffilt(noise(n, rng), lambda fr: bp(fr, f, 6) + 0.4 * bp(fr, 2 * f, 6))
        br /= max(np.abs(br).max(), 1e-9)
        return (y + 0.35 * br) * env_ar(n, 0.06, dur * 0.6) * a

    scale = (880, 987.8, 1108.7, 1318.5, 1480)
    if event == "ambient":
        out = zeros(1.4)
        tm = 0.0
        for i in range((3, 2, 3)[v % 3]):
            f = scale[int(rng.integers(0, len(scale)))]
            place(out, note(f, _u(rng, 0.28, 0.45), 0.7 + 0.3 * rng.random()), tm)
            tm += _u(rng, 0.22, 0.32)
        return reverb(out, rng, rt=2.0, wet=0.45)
    if event == "hurt":
        out = zeros(0.4)
        for i in range(5):
            place(out, note(scale[(i * 2 + v) % 5] * 1.06, 0.07), i * 0.045, 0.8)
        return reverb(out, rng, rt=1.2, wet=0.3)
    n = n_of(1.2)
    y = tone(logc(n, [(0, 1320), (1, 440)]), (1, 0.2, 0.05), rng) * lin(n, [(0, 0), (0.05, 1), (1, 0)])
    br = ffilt(noise(n, rng), lambda f: bp(f, 900, 1.2)) * lin(n, [(0, 0), (0.6, 0.15), (1, 0)])
    br /= max(np.abs(br).max(), 1e-9)
    return reverb(y + 0.3 * br, rng, rt=2.2, wet=0.45)


def gale(event, v, rng):
    if event == "ambient":
        w = wind(1.4, rng, [(0, 500), (0.5, 1300), (1, 700)], q=3, amp_pts=((0, 0), (0.3, 1), (1, 0)))
        w /= max(np.abs(w).max(), 1e-9)
        out = zeros(1.5)
        f = _u(rng, 1150, 1350)
        for i in range((5, 4, 6)[v % 3]):
            place(out, chirp(0.09, [(0, f), (1, f * 0.9)], harm=(1, 0.15), rng=rng, attack=0.01, release=0.04), 0.25 + i * 0.12,
                  0.6)
            f *= 0.94
        return mix(w * 0.7, out)
    if event == "hurt":
        w = wind(0.35, rng, [(0, 600), (1, 2200)], q=2, amp_pts=((0, 0), (0.15, 1), (1, 0)))
        w /= max(np.abs(w).max(), 1e-9)
        return mix(w, chirp(0.15, [(0, 1600), (1, 1300)], harm=(1, 0.2), rough=0.2, rng=rng) * 0.5)
    w = wind(1.6, rng, [(0, 1800), (1, 250)], q=2, amp_pts=((0, 0), (0.1, 1), (1, 0)))
    w /= max(np.abs(w).max(), 1e-9)
    return reverb(mix(w, chirp(0.8, [(0, 1400), (1, 500)], harm=(1, 0.15), rng=rng, release=0.4) * 0.35), rng, rt=1.8, wet=0.3)


def rime(event, v, rng):
    if event == "ambient":
        w = wind(1.5, rng, [(0, 900), (0.5, 1700 + 200 * v), (1, 1100)], q=6, amp_pts=((0, 0), (0.4, 1), (1, 0)))
        w /= max(np.abs(w).max(), 1e-9)
        return reverb(mix(w * 0.8, tinkles(rng, 1.3, 7, 4000, 7500, (0.1, 0.35)) * 0.25), rng, rt=2.4, wet=0.35)
    if event == "hurt":
        crack = resonate(impulses(0.05, [0, 0.008, 0.019], [1, 0.6, 0.4]), [1300, 2700, 4100], [0.02, 0.012, 0.008], [1, 0.7, 0.4])
        return mix(crack, tinkles(rng, 0.25, 10, 3500, 8500, (0.05, 0.25)) * 0.4,
                   wind(0.4, rng, [(0, 1500), (1, 2500)], q=3, amp_pts=((0, 0), (0.2, 1), (1, 0))) * 0.3 / 3)
    w = wind(1.8, rng, [(0, 2200), (1, 500)], q=5, amp_pts=((0, 0), (0.1, 1), (1, 0)))
    w /= max(np.abs(w).max(), 1e-9)
    sh = tinkles(rng, 0.6, 30, 3000, 7500, (0.04, 0.25), ((0, 1), (1, 0.2)))
    return reverb(mix(w * 0.7, sh * 0.5), rng, rt=2.6, wet=0.35)


def glass(event, v, rng):
    if event == "ambient":
        y = whisper(1.1, [(0, "i"), (0.5, "e"), (1, "u")], rng, body=1.1, amp_pts=[(0, 0), (0.4, 0.8), (1, 0)]) * 0.5
        out = zeros(1.6)
        place(out, glass_ring(rng, _u(rng, 1500, 2300), 1.3), 0.1)
        if v != 1:
            place(out, glass_ring(rng, _u(rng, 1500, 2300) * 1.5, 1.0), 0.45, 0.6)
        return reverb(mix(out, y), rng, rt=2.2, wet=0.4)
    if event == "hurt":
        hit = ffilt(noise(n_of(0.06), rng), lambda f: hp(f, 2500, 2)) * env_exp(n_of(0.06), 0.001, 0.015)
        return reverb(mix(hit * 0.6, tinkles(rng, 0.2, 12, 2500, 7500, (0.05, 0.3))), rng, rt=1.4, wet=0.3)
    crack = ffilt(noise(n_of(0.1), rng), lambda f: hp(f, 1800, 2)) * env_exp(n_of(0.1), 0.001, 0.03)
    sh = tinkles(rng, 0.5, 40, 2200, 7000, (0.04, 0.25), ((0, 1), (1, 0.3)))
    ring = glass_ring(rng, 1900, 1.6)
    n = len(ring)
    ring = ring * lin(n, [(0, 1), (1, 1)])
    wh = whisper(1.2, [(0, "a"), (1, "u")], rng, body=1.1, amp_pts=[(0, 0.6), (1, 0)]) * 0.35
    return reverb(mix(crack * 0.8, sh * 0.8, ring * 0.4, np.concatenate([zeros(0.3), wh])), rng, rt=2.6, wet=0.4)


def void(event, v, rng):
    def swell(dur, fc):
        n = n_of(dur)
        y = ffilt(noise(n, rng), lambda f: bp(f, fc, 1.5)) * lin(n, [(0, 0), (0.85, 1), (1, 0)]) ** 2
        return y / max(np.abs(y).max(), 1e-9)

    def sub(dur, f0, f1):
        n = n_of(dur)
        y = tone(logc(n, [(0, f0), (1, f1)]), (1, 0.4, 0.15))
        return y * lin(n, [(0, 0), (0.4, 1), (1, 0)])

    if event == "ambient":
        if v == 1:   # wet tendril slither
            n = n_of(1.1)
            am = 0.5 + 0.5 * np.sin(TAU * 11 * np.arange(n) / SR + 4 * smooth_noise(n, 3, rng))
            tt = np.linspace(0, 1.1, 32)
            fcs = logc(32, [(0, 350), (0.5, 800), (1, 420)])
            y = tvfilt(noise(n, rng), lambda tc, f: bp(f, np.interp(tc[:, 0], tt, fcs)[:, None], 2.5)) * am
            y = y * lin(n, [(0, 0), (0.3, 1), (1, 0)])
            return mix(y / max(np.abs(y).max(), 1e-9), sub(1.1, 52, 46) * 0.5)
        ch = mix(chirp(1.6, [(0, 311), (1, 300)], harm=(1, 0.3), rng=rng, attack=0.5, release=0.5),
                 chirp(1.6, [(0, 466), (1, 452)], harm=(1, 0.2), rng=rng, attack=0.6, release=0.5)) * 0.18
        return reverb(mix(sub(1.6, 48 + 4 * v, 44), swell(1.4, 600 + 300 * v) * 0.6, ch), rng, rt=2.8, wet=0.4, damp=2000)
    if event == "hurt":
        crack = splat(rng, 0.15, 2600, 700)
        gl = mix(chirp(0.5, [(0, 520), (1, 260)], harm=(1, 0.3), rng=rng), chirp(0.5, [(0, 740), (1, 350)], harm=(1, 0.2), rng=rng)) * 0.35
        return reverb(mix(crack, gl, sub(0.5, 70, 45) * 0.4), rng, rt=1.6, wet=0.3, damp=2200)
    ch = mix(chirp(1.8, [(0, 466), (1, 110)], harm=(1, 0.3), rng=rng, release=0.4),
             chirp(1.8, [(0, 622), (1, 150)], harm=(1, 0.2), rng=rng, release=0.4)) * 0.3
    sw = np.concatenate([swell(1.4, 900), zeros(0.6)])
    return reverb(mix(ch, sw * 0.6, sub(2.0, 80, 30) * 0.7, np.concatenate([zeros(1.4), thud(rng, 55, 0.3) * 0.6])),
                  rng, rt=3.0, wet=0.45, damp=1800)


# ================================================================ constructs
def scarecrow(event, v, rng):
    if event == "ambient":
        r = grains(0.9, [(0, 40), (0.5, 160), (1, 30)], (2200, 5000), rng, q=1.5) * 0.45
        c = wood_creak(0.6, rng, [(0, 40 + 10 * v), (1, 65)], body=_u(rng, 0.9, 1.1))
        c /= max(np.abs(c).max(), 1e-9)
        return mix(r, np.concatenate([zeros(0.25), c * 0.7]))
    if event == "hurt":
        r = grains(0.25, [(0, 600), (1, 150)], (2000, 6000), rng, q=1.5)
        knock = modal([210, 470, 890], [0.05, 0.03, 0.02], [1, 0.5, 0.3], rng)
        c = wood_creak(0.25, rng, [(0, 70), (1, 50)])
        c /= max(np.abs(c).max(), 1e-9)
        return mix(r * 0.6, knock * 0.9, c * 0.5)
    r = grains(1.2, [(0, 500), (0.4, 250), (1, 20)], (1800, 6000), rng, q=1.5, amp_pts=((0, 1), (1, 0.3)))
    c = wood_creak(0.9, rng, [(0, 60), (1, 18)], body=0.9)
    c /= max(np.abs(c).max(), 1e-9)
    return mix(r * 0.6, c * 0.6, np.concatenate([zeros(1.0), thud(rng, 90, 0.12) * 0.9]))


def rust(event, v, rng, big=False):
    s = 0.8 if big else 1.0
    if event == "ambient":
        if v == 1:   # heavy step clank
            out = zeros(1.0)
            place(out, thud(rng, 60 * s, 0.15), 0)
            place(out, metal_hit(rng, 180 * s, 0.25, 0.5) * 0.35, 0.01)
            return out
        c = metal_creak(1.0, rng, [(0, 30), (0.5, 45), (1, 25)], body=s * _u(rng, 0.9, 1.1))
        c /= max(np.abs(c).max(), 1e-9)
        hum = ffilt(noise(n_of(1.1), rng), lambda f: bp(f, 160 * s, 4)) * lin(n_of(1.1), [(0, 0), (0.5, 1), (1, 0)])
        hum /= max(np.abs(hum).max(), 1e-9)
        return mix(c * 0.8, hum * 0.3)
    if event == "hurt":
        hit = metal_hit(rng, _u(rng, 135, 160) * s, 0.5, 0.9)
        rat = grains(0.25, [(0, 300), (1, 40)], (1500, 4500), rng, q=3) * 0.4
        return mix(hit, rat)
    c = metal_creak(1.3, rng, [(0, 40), (1, 12)], body=0.85 * s)
    c /= max(np.abs(c).max(), 1e-9)
    out = zeros(2.6)
    place(out, c * 0.7, 0)
    for i, tm in enumerate((0.9, 1.15, 1.32)):
        place(out, metal_hit(rng, _u(rng, 120, 260) * s, 0.4, 0.7), tm, 0.6 - 0.1 * i)
    place(out, thud(rng, 55 * s, 0.3), 1.3, 0.9)
    return reverb(out, rng, rt=1.4, wet=0.2)


def clockwork(event, v, rng):
    def tick(a=1.0, hi=1.0):
        ex = impulses(0.002, [0])
        return resonate(ex, [2200 * hi, 3400 * hi, 5100 * hi], [0.006, 0.004, 0.003], [1, 0.7, 0.4]) * a

    def ticks(dur, rate_pts, hi=1.0):
        out = zeros(dur + 0.05)
        for i, tm in enumerate(click_train(dur, rate_pts, rng, jitter=0.04)):
            place(out, tick(0.6 + 0.4 * (i % 2), hi * (1.0 if i % 2 else 0.85)), tm)
        return out

    def whirr(dur, f=110):
        n = n_of(dur)
        fr = f * (1 + 0.05 * smooth_noise(n, 4, rng))
        y = ffilt(tone(fr, [1 / k for k in range(1, 20)], rng), lambda fq: lp(fq, 900, 2))
        return y / max(np.abs(y).max(), 1e-9) * lin(n, [(0, 0), (0.2, 1), (0.8, 1), (1, 0)])

    def sproing(dur=0.35, f0=1300, f1=280):
        n = n_of(dur)
        y = tone(logc(n, [(0, f0), (1, f1)]), (1, 0.3), rng) * env_exp(n, 0.001, dur * 0.35)
        return y * (1 + 0.5 * np.sin(TAU * 32 * np.arange(n) / SR))

    if event == "ambient":
        hi = (1.0, 1.15, 0.9)[v % 3]
        return mix(ticks(0.9, [(0, 8), (1, 8)], hi), whirr(1.0, (110, 140, 90)[v % 3]) * 0.12)
    if event == "hurt":
        return mix(sproing(0.3 + 0.05 * v, 1300 + 200 * v, 300) * 0.7, metal_hit(rng, 420, 0.15, 1.0) * 0.6)
    out = zeros(2.0)
    place(out, ticks(1.2, [(0, 18), (0.6, 7), (1, 2.5)]), 0)
    place(out, sproing(0.5, 1100, 160) * 0.6, 1.15)
    for i in range(4):
        place(out, metal_hit(rng, _u(rng, 400, 900), 0.12, 1.0) * 0.4, 1.3 + i * _u(rng, 0.05, 0.1))
    return out


def gargoyle(event, v, rng):
    def grind(dur):
        n = n_of(dur)
        y = ffilt(noise(n, rng), lambda f: lp(f, 700, 2) * hp(f, 80, 1)) * (1 + 0.7 * smooth_noise(n, 25, rng))
        return y / max(np.abs(y).max(), 1e-9) * lin(n, [(0, 0), (0.3, 1), (1, 0)])

    if event == "ambient":
        if v == 1:   # stone wing beats
            out = zeros(0.9)
            for i in range(2):
                n = n_of(0.3)
                w = ffilt(noise(n, rng), lambda f: bp(f, 350, 0.9)) * lin(n, [(0, 0), (0.4, 1), (1, 0)])
                place(out, w / max(np.abs(w).max(), 1e-9), i * 0.4)
            return out
        y = mix(grind(1.1) * 0.8, grains(1.0, [(0, 20), (1, 50)], (1500, 3500), rng, q=2) * 0.3)
        hum = modal([72, 113], [0.8, 0.6], [1, 0.4], rng, attack=0.3) * 0.25
        return mix(y, hum)
    if event == "hurt":
        crack = resonate(impulses(0.03, [0, 0.006], [1, 0.6]), [600, 1500, 3100], [0.02, 0.012, 0.006], [1, 0.6, 0.3])
        deb = grains(0.3, [(0, 300), (1, 30)], (1200, 4000), rng, q=2)
        return mix(crack, deb * 0.5)
    deb = grains(1.3, [(0, 400), (0.5, 150), (1, 10)], (800, 4000), rng, q=2, amp_pts=((0, 1), (1, 0.3)))
    return reverb(mix(grind(0.6), deb * 0.6, np.concatenate([zeros(0.9), thud(rng, 58, 0.35)])), rng, rt=1.5, wet=0.2)


def bellshard(event, v, rng):
    def sizzle(dur, lvl):
        return grains(dur, [(0, 40), (1, 40)], (4000, 8000), rng, q=1.2, glen=(0.001, 0.003)) * lvl

    if event == "ambient":
        out = zeros(1.4)
        place(out, bell(rng, _u(rng, 620, 760), 0.6, cracked=0.4), 0.05, 0.6)
        if v != 1:
            place(out, bell(rng, _u(rng, 900, 1100), 0.4, cracked=0.4), 0.4, 0.35)
        return mix(out, sizzle(1.2, 0.25))
    if event == "hurt":
        return mix(metal_hit(rng, _u(rng, 900, 1100), 0.18, 1.0, ratios=(1, 2.76, 5.4, 8.9)), sizzle(0.3, 0.5))
    y = bell(rng, 560, 1.2, cracked=0.8)
    hiss = ffilt(noise(n_of(1.5), rng), lambda f: hp(f, 2500, 2)) * lin(n_of(1.5), [(0, 0), (0.1, 1), (1, 0)])
    hiss /= max(np.abs(hiss).max(), 1e-9)
    return mix(y, hiss * 0.15, sizzle(1.2, 0.3))


def herald(event, v, rng):
    if event == "ambient":
        f = (196.0, 174.6, 220.0)[v % 3]
        y = bell(rng, f, 2.6, cracked=0.15)
        return reverb(y, rng, rt=3.5, wet=0.4, damp=2500)
    if event == "hurt":
        y = bell(rng, _u(rng, 250, 290), 0.5, cracked=0.5)
        return mix(y, grains(0.3, [(0, 300), (1, 40)], (1500, 4500), rng, q=3) * 0.3)
    y = bell(rng, 146.8, 3.2, cracked=0.6)
    n = n_of(3.5)
    rumble = ffilt(noise(n, rng), lambda f: lp(f, 120, 2)) * lin(n, [(0, 0), (0.2, 1), (1, 0)])
    rumble /= max(np.abs(rumble).max(), 1e-9)
    return reverb(mix(y, rumble * 0.4), rng, rt=4.0, wet=0.45, damp=2200)


# ================================================================ insects & oozes
def chitter(rng, dur, rate_pts, lo, hi):
    out = zeros(dur + 0.05)
    for tm in click_train(dur, rate_pts, rng, jitter=0.25):
        f = _u(rng, lo, hi)
        place(out, resonate(impulses(0.002, [0]), [f, f * 1.7], [0.004, 0.003], [1, 0.5]), tm, _u(rng, 0.4, 1.0))
    return out


def prism(event, v, rng):
    if event == "ambient":
        c = chitter(rng, 0.45, [(0, 28), (1, 34)], 2400, 4200)
        out = zeros(1.2)
        place(out, c, 0)
        place(out, glass_ring(rng, _u(rng, 2400, 3200), 0.35) * 0.25, 0.35 + 0.1 * v)
        return out
    if event == "hurt":
        hiss = breath_burst(0.22, 4200, 1.4, rng) * 0.4
        return mix(hiss, chitter(rng, 0.2, [(0, 50), (1, 40)], 2600, 4500), tinkles(rng, 0.15, 5, 3000, 7000, (0.05, 0.2)) * 0.4)
    c = chitter(rng, 1.0, [(0, 40), (1, 4)], 2200, 4000)
    ring = glass_ring(rng, 2600, 0.6)
    return mix(c, np.concatenate([zeros(0.25), ring * 0.3]), breath_burst(0.6, 4000, 1.4, rng) * 0.15)


def chitin(event, v, rng):
    if event == "ambient":
        c = chitter(rng, 0.5, [(0, 22), (0.5, 35), (1, 20)], 1200, 2600)
        sk = grains(0.6, [(0, 60), (1, 60)], (2500, 5000), rng, q=2, glen=(0.001, 0.003)) * 0.3
        return mix(c, sk, np.concatenate([zeros(0.55), breath_burst(0.25, 3200, 1.3, rng) * 0.25]))
    if event == "hurt":
        n = n_of(0.3)
        tt = np.linspace(0, 0.3, 16)
        fcs = logc(16, [(0, 2000), (1, 4200)])
        sh = tvfilt(noise(n, rng), lambda tc, f: bp(f, np.interp(tc[:, 0], tt, fcs)[:, None], 3)) * env_ar(n, 0.005, 0.15)
        sh /= max(np.abs(sh).max(), 1e-9)
        return mix(sh * 0.7, chirp(0.22, [(0, 1800), (1, 1500)], harm=(1, 0.3), rough=0.5, rough_rate=150, rng=rng) * 0.4)
    return mix(chitter(rng, 1.1, [(0, 35), (1, 3)], 1100, 2400),
               breath_burst(0.9, 3000, 1.2, rng) * 0.3 * lin(n_of(0.9), [(0, 1), (1, 0)]),
               np.concatenate([zeros(0.7), grains(0.4, [(0, 100), (1, 10)], (1500, 4000), rng) * 0.4]))


def ooze(event, v, rng):
    def bubbles(dur, count, lo, hi, lvl=1.0):
        out = zeros(dur + 0.1)
        for _ in range(count):
            place(out, bubble(_u(rng, lo, hi), _u(rng, 0.03, 0.08), rng, rise=_u(rng, 0.3, 0.7)), _u(rng, 0, dur), _u(rng, 0.4, 1.0) * lvl)
        return out

    if event == "ambient":
        sq = splat(rng, 0.3, 700, 300) * 0.6
        return mix(bubbles(0.7, 5 + v, 220, 600), np.concatenate([zeros(0.1 * v), sq]))
    if event == "hurt":
        return mix(splat(rng, 0.2, 1500, 350), bubbles(0.2, 4, 300, 800, 0.6))
    out = zeros(1.4)
    place(out, splat(rng, 0.35, 1100, 200), 0)
    place(out, bubbles(0.6, 10, 180, 500, 0.7), 0.1)
    for i in range(3):
        place(out, bubble(_u(rng, 900, 1300), 0.05, rng, rise=0.6), 0.75 + i * _u(rng, 0.12, 0.2), 0.35)
    return out


def tar(event, v, rng):
    def sizzle(dur, lvl):
        return grains(dur, [(0, 30), (1, 30)], (4000, 8500), rng, q=1.2, glen=(0.001, 0.003)) * lvl

    if event == "ambient":
        out = zeros(1.0)
        for i in range(3 + v % 2):
            place(out, bubble(_u(rng, 90, 220), _u(rng, 0.08, 0.15), rng, rise=_u(rng, 0.4, 0.9)), _u(rng, 0, 0.8), _u(rng, 0.6, 1.0))
        return mix(ffilt(out, lambda f: lp(f, 1200, 2)), sizzle(1.0, 0.2))
    if event == "hurt":
        n = n_of(0.35)
        hiss = ffilt(noise(n, rng), lambda f: hp(f, 2200, 2) * lp(f, 7000, 2)) * env_exp(n, 0.003, 0.12)
        hiss /= max(np.abs(hiss).max(), 1e-9)
        return mix(hiss * 0.3, splat(rng, 0.2, 800, 200), sizzle(0.3, 0.25))
    out = zeros(1.8)
    place(out, splat(rng, 0.4, 700, 120), 0)
    place(out, bubble(120, 0.25, rng, rise=0.8), 0.05)
    sz = sizzle(1.6, 0.35)
    return mix(out, sz * lin(len(sz), [(0, 1), (1, 0)]))


# ================================================================ registry
FAMILIES = {
    # name: (designer, attenuation distance)
    "vermin": (vermin, 16), "brigand": (brigand, 16), "ghoul": (ghoul, 16),
    "bogborn": (lambda e, v, r: ghoul(e, v, r, wet=True), 16), "crone": (crone, 16), "sorceress": (sorceress, 32),
    "priest": (priest, 20), "choir": (choir, 24), "whisper": (whisperer, 16), "hound": (hound, 16),
    "jackal": (lambda e, v, r: hound(e, v, r, jackal=True), 16), "frostwolf": (frostwolf, 24),
    "bear": (bear, 20), "behemoth": (lambda e, v, r: bear(e, v, r, big=True), 48), "boar": (boar, 16),
    "ram": (ram, 20), "raptor": (raptor, 24), "crow": (crow, 20), "wisp": (wisp, 16), "gale": (gale, 20),
    "rime": (rime, 20), "glass": (glass, 20), "void": (void, 24), "scarecrow": (scarecrow, 16),
    "rust": (rust, 20), "colossus": (lambda e, v, r: rust(e, v, r, big=True), 32), "clockwork": (clockwork, 16),
    "gargoyle": (gargoyle, 20), "bellshard": (bellshard, 20), "herald": (herald, 48), "prism": (prism, 16),
    "chitin": (chitin, 16), "ooze": (ooze, 16), "tar": (tar, 16), "toad": (toad, 16),
}
EVENTS = {"ambient": 3, "hurt": 3, "death": 2}
LOUDNESS = {"ambient": -17.5, "hurt": -14.0, "death": -15.0}   # dBFS, loudest 300 ms
MAX_LEN = {"ambient": 2.6, "hurt": 1.2, "death": 3.2}           # seconds; bosses get BOSS_LEN
BOSS_LEN = {"herald": {"ambient": 4.0, "death": 5.0}, "behemoth": {"ambient": 3.0, "death": 4.0}}
