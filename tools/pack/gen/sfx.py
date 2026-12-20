"""Small procedural audio toolkit (numpy only) for the RESONA mob voices (gen/mob_sounds.py).

Everything works on mono float64 arrays at ``SR``. Conventions:
  * noise is filtered first (zero-phase FFT filters) and enveloped afterwards, so nothing smears in time;
  * transients go through causal resonators (``resonate``/``modal``), never through zero-phase filters
    (those ring *before* the hit);
  * every random draw comes from an explicit ``np.random.Generator`` so output is deterministic.
"""
from __future__ import annotations

import numpy as np

SR = 22050
TAU = 2 * np.pi


# ---------------------------------------------------------------- basics
def n_of(dur: float) -> int:
    return max(1, int(round(dur * SR)))


def zeros(dur: float) -> np.ndarray:
    return np.zeros(n_of(dur))


def lin(n: int, pts) -> np.ndarray:
    """Piecewise-linear curve over normalised time: pts = [(frac, value), ...]."""
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    return np.interp(np.linspace(0.0, 1.0, n), xs, ys)


def logc(n: int, pts) -> np.ndarray:
    """Like ``lin`` but interpolates in the log domain (pitches, formants)."""
    return np.exp(lin(n, [(x, np.log(max(v, 1e-6))) for x, v in pts]))


def env_ar(n: int, attack: float, release: float, curve: float = 2.0) -> np.ndarray:
    """Smooth attack (sin^2) and release (power curve) inside n samples."""
    e = np.ones(n)
    a = min(n, max(1, int(attack * SR)))
    r = min(n - a, max(1, int(release * SR))) if n > a else 0
    e[:a] = np.sin(np.linspace(0, np.pi / 2, a)) ** 2
    if r > 0:
        e[n - r:] *= np.linspace(1, 0, r) ** curve
    return e


def env_exp(n: int, attack: float, decay: float) -> np.ndarray:
    t = np.arange(n) / SR
    return (1 - np.exp(-t / max(attack, 1e-4))) * np.exp(-t / max(decay, 1e-4))


def place(out: np.ndarray, x: np.ndarray, at: float, gain: float = 1.0) -> np.ndarray:
    i = int(round(at * SR))
    if i >= len(out) or i + len(x) <= 0:
        return out
    j = min(len(out), i + len(x))
    s = max(0, -i)
    out[max(i, 0):j] += gain * x[s:s + j - max(i, 0)]
    return out


def mix(*parts) -> np.ndarray:
    n = max(len(p) for p in parts)
    out = np.zeros(n)
    for p in parts:
        out[:len(p)] += p
    return out


def pad(x: np.ndarray, dur: float) -> np.ndarray:
    return np.concatenate([x, np.zeros(n_of(dur))])


# ---------------------------------------------------------------- filters
def bp(f, fc, q):
    f = np.maximum(f, 1.0)
    return 1.0 / np.sqrt(1.0 + (q * (f / fc - fc / f)) ** 2)


def lp(f, fc, order=2):
    return 1.0 / np.sqrt(1.0 + (np.maximum(f, 0) / fc) ** (2 * order))


def hp(f, fc, order=2):
    f = np.maximum(f, 1e-3)
    return 1.0 / np.sqrt(1.0 + (fc / f) ** (2 * order))


def _nfft(n: int) -> int:
    return 1 << int(np.ceil(np.log2(max(n, 2))))


def ffilt(x: np.ndarray, resp) -> np.ndarray:
    """Zero-phase filter with a magnitude response resp(freqs). Use on noise before enveloping."""
    n = len(x)
    m = _nfft(2 * n)
    f = np.fft.rfftfreq(m, 1 / SR)
    return np.fft.irfft(np.fft.rfft(x, m) * resp(f), m)[:n]


def fftconv(x: np.ndarray, k: np.ndarray) -> np.ndarray:
    n = len(x) + len(k) - 1
    m = _nfft(n)
    return np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(k, m), m)[:n]


def tvfilt(x: np.ndarray, gain_fn, nfft: int = 1024, hop: int = 256) -> np.ndarray:
    """Time-varying zero-phase filter: gain_fn(t[frames,1], f[1,bins]) -> gains. Hann/Hann OLA."""
    n = len(x)
    xp = np.concatenate([np.zeros(nfft), x, np.zeros(nfft)])
    win = np.hanning(nfft + 1)[:-1]
    frames = (len(xp) - nfft) // hop + 1
    idx = np.arange(nfft)[None, :] + hop * np.arange(frames)[:, None]
    F = np.fft.rfft(xp[idx] * win, axis=1)
    f = np.fft.rfftfreq(nfft, 1 / SR)
    tc = (np.arange(frames) * hop + nfft / 2 - nfft) / SR
    G = gain_fn(tc[:, None], f[None, :])
    yf = np.fft.irfft(F * G, nfft, axis=1) * win
    y = np.zeros(len(xp))
    for i in range(frames):
        y[i * hop:i * hop + nfft] += yf[i]
    y /= 1.5  # sum of hann^2 at hop nfft/4
    return y[nfft:nfft + n]


# ---------------------------------------------------------------- sources
def noise(n: int, rng) -> np.ndarray:
    return rng.standard_normal(n)


def smooth_noise(n: int, cutoff: float, rng) -> np.ndarray:
    s = ffilt(rng.standard_normal(n + 2048), lambda f: lp(f, cutoff, 2))[1024:1024 + n]
    sd = s.std()
    return s / sd if sd > 0 else s


def band_noise(dur: float, fc: float, q: float, rng) -> np.ndarray:
    n = n_of(dur)
    return ffilt(noise(n, rng), lambda f: bp(f, fc, q))


def phase_of(freq: np.ndarray) -> np.ndarray:
    return TAU * np.cumsum(freq) / SR


def tone(freq, harm=(1.0,), rng=None, phase0=None) -> np.ndarray:
    """Harmonic tone following the frequency array ``freq``; partials above Nyquist fade out."""
    ph = phase_of(freq)
    out = np.zeros(len(freq))
    for k, a in enumerate(harm, start=1):
        if a == 0:
            continue
        p0 = 0.0 if rng is None else rng.uniform(0, TAU)
        out += a * np.sin(k * ph + p0) * lp(k * freq, SR * 0.42, 6)
    return out


def chirp(dur: float, fpts, harm=(1.0, 0.3, 0.1), rough: float = 0.0, rough_rate: float = 60.0,
          vib=(0.0, 0.0), rng=None, attack=0.008, release=0.04) -> np.ndarray:
    """Pitched call (squeak, screech, whistle) with an optional rough AM."""
    n = n_of(dur)
    f = logc(n, fpts)
    if vib[1] > 0:
        f = f * (1 + vib[1] * np.sin(TAU * vib[0] * np.arange(n) / SR))
    y = tone(f, harm, rng)
    if rough > 0:
        y *= 1 + rough * smooth_noise(n, rough_rate, rng)
    return y * env_ar(n, attack, release)


# ---------------------------------------------------------------- resonators / modal
def damped(dur: float, freq: float, decay: float, rng=None, glide: float = 0.0) -> np.ndarray:
    n = n_of(dur)
    t = np.arange(n) / SR
    f = freq * (1 + glide * t / max(dur, 1e-3))
    p0 = 0.0 if rng is None else rng.uniform(0, TAU)
    return np.sin(phase_of(f) + p0) * np.exp(-t / decay)


def modal(freqs, decays, amps, rng=None, attack: float = 0.0015, beat: float = 0.0, tail: float = 4.0) -> np.ndarray:
    """Sum of exponentially decaying partials (bells, metal, glass, stone). ``beat`` adds a detuned twin."""
    dur = max(decays) * tail
    n = n_of(dur)
    t = np.arange(n) / SR
    out = np.zeros(n)
    for f, d, a in zip(freqs, decays, amps):
        if f >= SR * 0.45:
            continue
        p0 = 0.0 if rng is None else rng.uniform(0, TAU)
        out += a * np.sin(TAU * f * t + p0) * np.exp(-t / d)
        if beat:
            out += a * 0.7 * np.sin(TAU * f * (1 + beat) * t + p0 * 1.7) * np.exp(-t / (d * 0.9))
    return out * (1 - np.exp(-t / attack))


def resonate(x: np.ndarray, freqs, decays, amps) -> np.ndarray:
    """Causal resonator bank driven by x (clicks, stick-slip pulses)."""
    dur = max(decays) * 5
    n = n_of(dur)
    t = np.arange(n) / SR
    k = np.zeros(n)
    for f, d, a in zip(freqs, decays, amps):
        if f < SR * 0.45:
            k += a * np.sin(TAU * f * t) * np.exp(-t / d)
    return fftconv(x, k)


def impulses(dur: float, times, amps=None) -> np.ndarray:
    out = zeros(dur)
    for i, tm in enumerate(times):
        j = int(tm * SR)
        if 0 <= j < len(out):
            out[j] += 1.0 if amps is None else amps[i]
    return out


def click_train(dur: float, rate_pts, rng, jitter: float = 0.15, amp_jitter: float = 0.4) -> list:
    """Times of clicks whose rate (Hz) follows rate_pts over the duration."""
    times = []
    tm = 0.0
    while tm < dur:
        r = float(np.interp(tm / dur, [p[0] for p in rate_pts], [p[1] for p in rate_pts]))
        times.append(tm)
        tm += (1.0 / max(r, 0.5)) * (1 + jitter * rng.uniform(-1, 1))
    return times


def grains(dur: float, rate_pts, fc_range, rng, q: float = 2.0, glen=(0.002, 0.006), amp_pts=None) -> np.ndarray:
    """Sparse little noise grains (rustle, sizzle, crumble, debris)."""
    out = zeros(dur + glen[1] * 2)
    tm = 0.0
    while tm < dur:
        r = float(np.interp(tm / dur, [p[0] for p in rate_pts], [p[1] for p in rate_pts]))
        a = 1.0 if amp_pts is None else float(np.interp(tm / dur, [p[0] for p in amp_pts], [p[1] for p in amp_pts]))
        gl = rng.uniform(*glen)
        g = band_noise(gl, rng.uniform(*fc_range), q, rng) * np.hanning(n_of(gl))
        place(out, g * a * rng.uniform(0.3, 1.0), tm)
        tm += rng.exponential(1.0 / max(r, 0.5))
    return out


def stickslip(dur: float, rate_pts, rng, jitter: float = 0.25) -> np.ndarray:
    """Impulse train of a creak (wood/metal friction): irregular, slowly varying rate."""
    times = click_train(dur, rate_pts, rng, jitter=jitter)
    amps = [rng.uniform(0.4, 1.0) for _ in times]
    return impulses(dur, times, amps)


def bubble(freq: float, dur: float, rng, rise: float = 0.5) -> np.ndarray:
    """Minnaert-style bubble: rising sine with a quick decay."""
    n = n_of(dur)
    t = np.arange(n) / SR
    f = freq * (1 + rise * t / dur)
    return np.sin(phase_of(f) + rng.uniform(0, TAU)) * np.exp(-t / (dur * 0.35)) * (1 - np.exp(-t / 0.002))


# ---------------------------------------------------------------- voice (additive + formants)
VOWELS = {
    # F1..F4 (adult male), relative formant amplitudes
    "a": ((730, 1090, 2440, 3400), (1.0, 0.65, 0.3, 0.15)),
    "o": ((570, 840, 2410, 3300), (1.0, 0.55, 0.2, 0.1)),
    "u": ((320, 870, 2240, 3300), (1.0, 0.3, 0.1, 0.05)),
    "e": ((530, 1840, 2480, 3500), (1.0, 0.55, 0.35, 0.15)),
    "i": ((280, 2290, 3010, 3700), (1.0, 0.4, 0.35, 0.2)),
    "uh": ((640, 1190, 2390, 3400), (1.0, 0.6, 0.25, 0.12)),
    "er": ((490, 1350, 1690, 3300), (1.0, 0.6, 0.4, 0.12)),
    "ae": ((660, 1720, 2410, 3400), (1.0, 0.6, 0.3, 0.15)),
    "m": ((270, 1000, 2200, 3300), (1.0, 0.12, 0.06, 0.03)),
}
BANDWIDTH = (90, 110, 160, 220)


def _formant_tracks(n: int, vowels, body: float):
    """vowels: [(frac, name), ...] -> (F[4][n], A[4][n])."""
    xs = [v[0] for v in vowels]
    F, A = [], []
    for i in range(4):
        fy = [np.log(VOWELS[v[1]][0][i] * body) for v in vowels]
        ay = [VOWELS[v[1]][1][i] for v in vowels]
        F.append(np.exp(np.interp(np.linspace(0, 1, n), xs, fy)))
        A.append(np.interp(np.linspace(0, 1, n), xs, ay))
    return F, A


def _formant_gain(f, F, A, bwscale):
    g = 0.015
    for i in range(4):
        b = BANDWIDTH[i] * bwscale
        g = g + A[i] / (1.0 + ((f - F[i]) / b) ** 2)
    return g


def vox(dur: float, f0_pts, vowels, rng, body: float = 1.0, tilt: float = 1.1, rough: float = 0.0,
        sub: float = 0.0, jitter: float = 0.01, vib=(5.0, 0.0), breath: float = 0.08, bw: float = 1.0,
        amp_pts=None, attack: float = 0.02, release: float = 0.08, rough_rate: float = 40.0) -> np.ndarray:
    """Formant voice: harmonics of f0 shaped by moving vowel formants, plus breath noise through them.

    body < 1 = bigger creature (lower formants), > 1 = smaller. rough = noisy AM (growl, rasp),
    sub = period doubling (f0/2 subharmonic, the 'growl' of beasts and vocal fry).
    """
    n = n_of(dur)
    t = np.arange(n) / SR
    f0 = logc(n, f0_pts)
    if jitter:
        f0 = f0 * (1 + jitter * smooth_noise(n, 25, rng))
    if vib[1]:
        f0 = f0 * (1 + vib[1] * np.sin(TAU * vib[0] * t + rng.uniform(0, TAU)))
    F, A = _formant_tracks(n, vowels, body)
    ph = phase_of(f0)
    y = np.zeros(n)
    kmax = int(SR * 0.45 / max(f0.min(), 20))
    for k in range(1, min(kmax, 400) + 1):
        fk = k * f0
        g = _formant_gain(fk, F, A, bw) * k ** (-tilt) * lp(fk, SR * 0.42, 8)
        y += g * np.sin(k * ph + rng.uniform(0, TAU))
    if sub:
        y *= 1 + sub * np.sin(ph / 2 + rng.uniform(0, TAU))
    if rough:
        y *= 1 + rough * smooth_noise(n, rough_rate, rng)
    y /= max(np.abs(y).max(), 1e-9)
    if breath:
        Fm = [np.interp(np.linspace(0, 1, (n + 255) // 256 + 8), np.linspace(0, 1, n), Fi) for Fi in F]
        Am = [np.interp(np.linspace(0, 1, len(Fm[0])), np.linspace(0, 1, n), Ai) for Ai in A]
        tt = np.linspace(0, dur, len(Fm[0]))

        def gfn(tc, f):
            i = np.clip(np.searchsorted(tt, tc[:, 0]), 0, len(tt) - 1)
            Ff = [Fi[i][:, None] for Fi in Fm]
            Af = [Ai[i][:, None] for Ai in Am]
            return _formant_gain(f, Ff, Af, bw * 1.6) * hp(f, 300, 1) * lp(f, 2500 + 2500 * body, 2)

        b = tvfilt(noise(n, rng), gfn)
        b /= max(np.abs(b).max(), 1e-9)
        y = y + breath * b
    amp = np.ones(n) if amp_pts is None else lin(n, amp_pts)
    return y * amp * env_ar(n, attack, release)


def whisper(dur: float, vowels, rng, body: float = 1.0, amp_pts=None, attack=0.03, release=0.1) -> np.ndarray:
    """Unvoiced (breath-only) speech-like noise through moving formants."""
    return vox(dur, [(0, 100), (1, 100)], vowels, rng, body=body, breath=1.0, tilt=8.0, jitter=0,
               amp_pts=amp_pts, attack=attack, release=release)


# ---------------------------------------------------------------- space / mastering
def reverb(x: np.ndarray, rng, rt: float = 1.2, wet: float = 0.25, damp: float = 3500.0, pre: float = 0.012) -> np.ndarray:
    n = n_of(rt * 1.2)
    t = np.arange(n) / SR
    ir = ffilt(noise(n, rng), lambda f: lp(f, damp, 1) * hp(f, 120, 1)) * np.exp(-t * 6.9 / rt)
    ir[:n_of(pre)] = 0
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-12
    wetsig = fftconv(x, ir)
    out = np.zeros(len(wetsig))
    out[:len(x)] += x
    return out + wet * wetsig


def master(x: np.ndarray, target_db: float, peak: float = 0.89, max_len: float = 3.0) -> np.ndarray:
    """DC/rumble removal, loudness match on the loudest 300 ms, soft peak limit, fades, trim to max_len."""
    x = ffilt(x, lambda f: hp(f, 45, 2) * lp(f, SR * 0.46, 8))
    w = n_of(0.3)
    if len(x) > w:
        e = np.convolve(x ** 2, np.ones(w) / w, mode="valid")
        rms = np.sqrt(e.max())
    else:
        rms = np.sqrt(np.mean(x ** 2))
    x = x * (10 ** (target_db / 20) / max(rms, 1e-9))
    x = peak * np.tanh(x / peak)
    # trim trailing silence (< -60 dB), keep a short fade
    thr = 10 ** (-60 / 20)
    nz = np.nonzero(np.abs(x) > thr)[0]
    end = min(len(x), (nz[-1] + n_of(0.02)) if len(nz) else len(x))
    x = x[:end]
    m = n_of(max_len)
    if len(x) > m:   # long ring-outs: fade the last 40 % so the cut is inaudible
        x = x[:m].copy()
        k = int(m * 0.4)
        x[m - k:] *= np.linspace(1, 0, k) ** 2
    fi, fo = min(len(x), n_of(0.003)), min(len(x), n_of(0.02))
    x[:fi] *= np.linspace(0, 1, fi)
    x[len(x) - fo:] *= np.linspace(1, 0, fo)
    return x


def wav_bytes(x: np.ndarray) -> bytes:
    import struct
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2").tobytes()
    hdr = b"RIFF" + struct.pack("<I", 36 + len(pcm)) + b"WAVEfmt " + struct.pack("<IHHIIHH", 16, 1, 1, SR, SR * 2, 2, 16)
    return hdr + b"data" + struct.pack("<I", len(pcm)) + pcm
